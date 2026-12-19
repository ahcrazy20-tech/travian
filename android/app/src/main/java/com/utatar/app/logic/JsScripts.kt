package com.utatar.app.logic

import com.utatar.app.models.VillageInfo

/**
 * JavaScript snippets injected into the game WebView.
 * Ported from iOS WebViewContainer.swift, WebViewModel.swift, and SpyAttackBot.swift.
 */
object JsScripts {

    const val GAME_URL = "https://utatar.com/sign"

    const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    /**
     * Injected after page load to watch DOM changes and notify Android via JavascriptInterface.
     */
    val pageMonitorJS: String = """
        (function() {
            if (window.__utatarMonitorInstalled) return;
            window.__utatarMonitorInstalled = true;

            function notify(payload) {
                try {
                    if (window.AndroidGameObserver && window.AndroidGameObserver.postMessage) {
                        window.AndroidGameObserver.postMessage(JSON.stringify(payload));
                    }
                } catch (e) {}
            }

            var observer = new MutationObserver(function() {
                try {
                    var attackElements = document.querySelectorAll('.attack, .incoming, [class*="attack"], [class*="alert"]');
                    if (attackElements.length > 0) {
                        notify({
                            type: 'attackDetected',
                            count: attackElements.length
                        });
                    }
                } catch (e) {}
            });

            if (document.body) {
                observer.observe(document.body, { childList: true, subtree: true });
            }

            var originalAlert = window.alert;
            window.alert = function(msg) {
                notify({ type: 'alert', message: String(msg || '') });
                if (typeof originalAlert === 'function') {
                    originalAlert.apply(window, arguments);
                }
            };
        })();
    """.trimIndent()

    /**
     * Inspects current page resources, barracks troop inputs, and page metadata.
     */
    val detectTroopsAndStateJS: String = """
        (function() {
            function parseNum(txt) {
                if (!txt) return 0;
                var m = String(txt).replace(/[,.\s\u00a0]/g, '').match(/\d+/);
                return m ? parseInt(m[0], 10) : 0;
            }

            function findResource(selectors, keywords) {
                for (var i = 0; i < selectors.length; i++) {
                    var el = document.querySelector(selectors[i]);
                    if (el) {
                        var n = parseNum(el.textContent || el.innerText);
                        if (n >= 0) return n;
                    }
                }
                var body = document.body ? (document.body.innerText || '') : '';
                for (var j = 0; j < keywords.length; j++) {
                    var re = new RegExp(keywords[j] + '[^0-9]{0,12}([0-9][0-9,. ]{0,18})', 'i');
                    var m = body.match(re);
                    if (m) return parseNum(m[1]);
                }
                return 0;
            }

            var resources = {
                wood: findResource(['#l1', '#wood', '.wood', '[data-resource="wood"]', '.r1'], ['خشب', 'wood', 'lumber']),
                clay: findResource(['#l2', '#clay', '.clay', '[data-resource="clay"]', '.r2'], ['طين', 'clay']),
                iron: findResource(['#l3', '#iron', '.iron', '[data-resource="iron"]', '.r3'], ['حديد', 'iron']),
                wheat: findResource(['#l4', '#crop', '#wheat', '.wheat', '.crop', '[data-resource="wheat"]', '.r4'], ['قمح', 'wheat', 'crop'])
            };

            var inputs = Array.from(document.querySelectorAll('input[type="text"], input[type="number"], input:not([type])'));
            var troops = [];
            var sampleInputs = [];

            inputs.forEach(function(inp, idx) {
                var name = inp.name || inp.id || '';
                var cls = inp.className || '';
                if (sampleInputs.length < 10) {
                    sampleInputs.push((name || 'no-name') + ' | max=' + (inp.getAttribute('max') || '') + ' | cls=' + cls);
                }

                var isTroopLike = /^(t|unit|troop|u)\d+/i.test(name) ||
                    /troop|unit|train|soldier/i.test(name + ' ' + cls) ||
                    (inp.closest('.details, .troop, .unit, tr, .card') !== null && inp.type !== 'search' && inp.type !== 'password');

                if (!isTroopLike) return;

                var row = inp.closest('.details, .troop, .unit, tr, .card') || inp.parentElement;
                var labelText = '';
                if (row) {
                    var titleEl = row.querySelector('.tit, .name, h3, h4, strong, label, a');
                    labelText = titleEl ? (titleEl.textContent || '').trim() : (row.textContent || '').trim().slice(0, 40);
                }
                if (!labelText) labelText = name || ('جندي ' + (troops.length + 1));

                var maxVal = parseNum(inp.getAttribute('max') || inp.getAttribute('data-max') || '');
                if (!maxVal && row) {
                    var maxEl = row.querySelector('.max, a[onclick*="max"], [onclick*="value"], .available');
                    if (maxEl) maxVal = parseNum(maxEl.textContent || '');
                }

                troops.push({
                    id: name || ('troop_' + idx),
                    name: labelText.replace(/\s+/g, ' ').trim().slice(0, 40),
                    icon: '⚔️',
                    max: maxVal,
                    index: troops.length,
                    inputName: name
                });
            });

            return JSON.stringify({
                resources: resources,
                troops: troops,
                meta: {
                    url: location.href,
                    numInputs: inputs.length,
                    sampleInputs: sampleInputs
                }
            });
        })();
    """.trimIndent()

    val collectResourcesJS: String = """
        (function() {
            function parseNum(txt) {
                if (!txt) return 0;
                var m = String(txt).replace(/[,.\s\u00a0]/g, '').match(/\d+/);
                return m ? parseInt(m[0], 10) : 0;
            }
            function read(selectors) {
                for (var i = 0; i < selectors.length; i++) {
                    var el = document.querySelector(selectors[i]);
                    if (el) return parseNum(el.textContent || el.innerText);
                }
                return 0;
            }
            return JSON.stringify({
                wood: read(['#l1', '#wood', '.wood', '.r1']),
                clay: read(['#l2', '#clay', '.clay', '.r2']),
                iron: read(['#l3', '#iron', '.iron', '.r3']),
                wheat: read(['#l4', '#crop', '#wheat', '.wheat', '.crop', '.r4'])
            });
        })();
    """.trimIndent()

    val autoCollectJS: String = """
        (function() {
            var collectButtons = document.querySelectorAll('.collect, .gather, [class*="collect"], [class*="gather"], button[onclick*="collect"]');
            var clicked = 0;
            collectButtons.forEach(function(btn) {
                if (btn.offsetParent !== null && !btn.disabled) {
                    btn.click();
                    clicked++;
                }
            });
            return JSON.stringify({ clicked: clicked });
        })();
    """.trimIndent()

    val autoBuildJS: String = """
        (function() {
            var buildButtons = document.querySelectorAll('.build, .upgrade, button[class*="build"], button[class*="upgrade"], a[class*="upgrade"]');
            for (var i = 0; i < buildButtons.length; i++) {
                var btn = buildButtons[i];
                if (btn.offsetParent !== null && !btn.disabled && !btn.classList.contains('disabled')) {
                    btn.click();
                    return JSON.stringify({ clicked: true, text: (btn.textContent || '').trim() });
                }
            }
            return JSON.stringify({ clicked: false });
        })();
    """.trimIndent()

    val checkAttacksJS: String = """
        (function() {
            var alerts = document.querySelectorAll('.attack, .incoming, [class*="attack"], .alert-danger');
            return alerts.length > 0;
        })();
    """.trimIndent()

    val checkStorageFullJS: String = """
        (function() {
            var full = document.querySelectorAll('.full, .storage-full, [class*="full-storage"]');
            return full.length > 0;
        })();
    """.trimIndent()

    fun buildTrainTroopsJS(selections: List<Pair<String, Int>>): String {
        val pairsJson = selections.joinToString(",") { (name, count) ->
            "{\"inputName\":\"${BotLogic.escapeJsString(name)}\",\"count\":$count}"
        }
        return """
            (function() {
                var targets = [$pairsJson];
                var filled = 0;
                targets.forEach(function(t) {
                    var el = document.querySelector('input[name="' + t.inputName + '"]') ||
                             document.getElementById(t.inputName);
                    if (el && t.count > 0) {
                        el.value = String(t.count);
                        el.dispatchEvent(new Event('input', { bubbles: true }));
                        el.dispatchEvent(new Event('change', { bubbles: true }));
                        filled++;
                    }
                });
                if (filled > 0) {
                    var btn = document.querySelector('button[type="submit"], input[type="submit"], .train-btn, button[class*="train"]');
                    if (btn) btn.click();
                }
                return JSON.stringify({ filled: filled });
            })();
        """.trimIndent()
    }

    val scoutNearbyVillagesJS: String = """
        (function() {
            var villages = [];
            var nodes = document.querySelectorAll('.village, .tile, [data-x][data-y], tr[class*="village"]');
            nodes.forEach(function(node) {
                var x = parseInt(node.getAttribute('data-x') || '0', 10);
                var y = parseInt(node.getAttribute('data-y') || '0', 10);
                var nameEl = node.querySelector('.name, .title, a');
                var name = nameEl ? (nameEl.textContent || '').trim() : ('قرية (' + x + '|' + y + ')');
                var pop = parseInt((node.getAttribute('data-pop') || '0'), 10);
                var wood = parseInt((node.getAttribute('data-wood') || '0'), 10);
                var clay = parseInt((node.getAttribute('data-clay') || '0'), 10);
                var iron = parseInt((node.getAttribute('data-iron') || '0'), 10);
                var wheat = parseInt((node.getAttribute('data-wheat') || '0'), 10);
                var wall = parseInt((node.getAttribute('data-wall') || '0'), 10);
                var alliance = node.getAttribute('data-alliance') || '';
                if (!isNaN(x) && !isNaN(y) && (x !== 0 || y !== 0 || name.length > 0)) {
                    villages.push({
                        name: name,
                        x: x,
                        y: y,
                        distance: Math.sqrt(x * x + y * y),
                        population: isNaN(pop) ? 0 : pop,
                        wood: isNaN(wood) ? 0 : wood,
                        clay: isNaN(clay) ? 0 : clay,
                        iron: isNaN(iron) ? 0 : iron,
                        wheat: isNaN(wheat) ? 0 : wheat,
                        hasTroops: node.classList.contains('has-troops'),
                        estimatedDefense: 0,
                        wallLevel: isNaN(wall) ? 0 : wall,
                        isActive: node.classList.contains('active'),
                        alliance: alliance
                    });
                }
            });
            return JSON.stringify(villages);
        })();
    """.trimIndent()

    val scanVillageDetailsJS: String = """
        (function() {
            function parseNum(txt) {
                var m = String(txt || '').replace(/[,.\s\u00a0]/g, '').match(/\d+/);
                return m ? parseInt(m[0], 10) : 0;
            }
            var wallEl = document.querySelector('.wall, [class*="wall"]');
            var wallLevel = wallEl ? parseNum(wallEl.textContent) : 0;
            var body = document.body ? (document.body.innerText || '') : '';
            var woodMatch = body.match(/(?:خشب|wood)[^0-9]{0,10}([0-9,.]+)/i);
            var clayMatch = body.match(/(?:طين|clay)[^0-9]{0,10}([0-9,.]+)/i);
            var ironMatch = body.match(/(?:حديد|iron)[^0-9]{0,10}([0-9,.]+)/i);
            var wheatMatch = body.match(/(?:قمح|wheat|crop)[^0-9]{0,10}([0-9,.]+)/i);
            return JSON.stringify({
                wallLevel: wallLevel,
                wood: woodMatch ? parseNum(woodMatch[1]) : 0,
                clay: clayMatch ? parseNum(clayMatch[1]) : 0,
                iron: ironMatch ? parseNum(ironMatch[1]) : 0,
                wheat: wheatMatch ? parseNum(wheatMatch[1]) : 0
            });
        })();
    """.trimIndent()

    fun buildSendAttackJS(village: VillageInfo, troopsCount: Int, raidOnly: Boolean): String {
        val safeName = BotLogic.escapeJsString(village.name)
        val attackType = if (raidOnly) "raid" else "normal"
        return """
            (function() {
                var xInput = document.querySelector('input[name="x"], #xCoordInput, input[id*="x"]');
                var yInput = document.querySelector('input[name="y"], #yCoordInput, input[id*="y"]');
                if (xInput && yInput) {
                    xInput.value = '${village.x}';
                    yInput.value = '${village.y}';
                    xInput.dispatchEvent(new Event('input', { bubbles: true }));
                    yInput.dispatchEvent(new Event('input', { bubbles: true }));
                }
                var troopInput = document.querySelector('input[name="t1"], input[name*="troop"], input[name*="unit"]');
                if (troopInput) {
                    troopInput.value = '$troopsCount';
                    troopInput.dispatchEvent(new Event('input', { bubbles: true }));
                    troopInput.dispatchEvent(new Event('change', { bubbles: true }));
                }
                var modeRadio = document.querySelector('input[type="radio"][value="$attackType"], input[type="radio"][value="4"]');
                if (modeRadio) modeRadio.checked = true;
                var submit = document.querySelector('button[type="submit"], input[type="submit"], #btn_ok, .attack-submit');
                var submitted = false;
                if (submit) {
                    submit.click();
                    submitted = true;
                }
                return JSON.stringify({ target: '$safeName', troops: $troopsCount, submitted: submitted });
            })();
        """.trimIndent()
    }

    val getAvailableTroopsJS: String = """
        (function() {
            var inputs = document.querySelectorAll('input[name^="t"], input[name*="troop"], input[name*="unit"]');
            var total = 0;
            inputs.forEach(function(inp) {
                var max = parseInt(inp.getAttribute('max') || '0', 10);
                if (!isNaN(max) && max > 0) total += max;
            });
            return total;
        })();
    """.trimIndent()

    val executeRetreatJS: String = """
        (function() {
            var buttons = document.querySelectorAll('.evade, .retreat, .send-away, [class*="retreat"], [class*="evade"]');
            for (var i = 0; i < buttons.length; i++) {
                if (buttons[i].offsetParent !== null) {
                    buttons[i].click();
                    return true;
                }
            }
            return false;
        })();
    """.trimIndent()
}
