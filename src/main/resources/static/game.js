document.addEventListener('DOMContentLoaded', () => {

    // =============================================================
    // ⚙️ 1. 設定画面（CPU人数選択・ゲーム作成）用処理
    // =============================================================
    const createGameBtn = document.getElementById('createGameBtn');
    const createGameForm = document.getElementById('createGameForm');

    const submitTarget = createGameForm || createGameBtn;
    if (submitTarget) {
        submitTarget.addEventListener('click', async (e) => {
            e.preventDefault();

            const cpuCountSelect = document.getElementById('cpuCountSelect');
            const userIdInput = document.getElementById('userIdInput') || document.querySelector('input[type="text"]');

            const cpuCount = cpuCountSelect ? cpuCountSelect.value : 5;
            const humanPlayerId = userIdInput ? userIdInput.value : 1;

            const params = new URLSearchParams();
            params.append('cpuCount', cpuCount);
            params.append('humanPlayerId', humanPlayerId);

            try {
                const response = await fetch('/api/game/create', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                    body: params
                });

                if (!response.ok) {
                    throw new Error('ゲーム作成レスポンスエラー');
                }

                const gameData = await response.json();
                window.location.href = `/game.html?gameId=${gameData.gameId}&humanPlayerId=${humanPlayerId}`;

            } catch (error) {
                console.error('ゲーム作成エラー:', error);
                alert('ゲームの作成に失敗しました。');
            }
        });
    }

    // =============================================================
    // 🐺 2. ゲームプレイ画面（フェーズ制御・各行動）用処理
    // =============================================================
    const displayGameIdElem = document.getElementById('displayGameId');

    let myRoleKey = '';
    let lastNightNotice = '';
    let divinedPlayerIds = []; // 🔮 占ったプレイヤーのIDを記録する配列

    if (displayGameIdElem) {
        const urlParams = new URLSearchParams(window.location.search);
        const gameId = urlParams.get('gameId') || 1;
        const humanPlayerId = urlParams.get('humanPlayerId') || 1;

        displayGameIdElem.textContent = gameId;

        // 役職名の日本語変換マップ 🗺️
        const roleNameMap = {
            'VILLAGER': '村人 🧑‍🌾',
            'WEREWOLF': '人狼 🐺',
            'SEER': '占い師 🔮',
            'FORTUNETELLER': '占い師 🔮',
            'BODYGUARD': '狩人 🛡️',
            'HUNTER': '狩人 🛡️'
        };

        // 👥 生存プレイヤーのみをプルダウンにセットする関数
        function updatePlayerDropdowns(players, werewolfPartners = []) {
            const suspectSelect = document.getElementById('suspectTargetSelect');
            const fakeTargetSelect = document.getElementById('fakeTargetSelect'); // 🐺 人狼用偽ターゲット
            const daySelect = document.getElementById('humanTargetSelect');
            const attackSelect = document.getElementById('attackTargetSelect');
            const guardSelect = document.getElementById('guardTargetSelect');
            const divineSelect = document.getElementById('divineTargetSelect');

            if (!players || !Array.isArray(players) || players.length === 0) return;

            const populate = (selectElem, filterSelf = true, filterWerewolves = false) => {
                if (!selectElem) return;
                selectElem.innerHTML = '';

                let count = 0;
                players.forEach(p => {
                    const alive = (p.isAlive !== false && p.alive !== false);

                    if (alive) {
                        // 自分自身の除外チェック
                        if (filterSelf && (String(p.playerId) === String(humanPlayerId) || p.name === 'あなた')) {
                            return;
                        }
                        // 🐺 人狼仲間の除外チェック（襲撃用）
                        if (filterWerewolves && werewolfPartners.includes(p.name)) {
                            return;
                        }
                        // 🔮 占い済みのプレイヤーを除外（占い用プルダウンのみ）💡
                        if (selectElem === divineSelect && divinedPlayerIds.includes(String(p.playerId))) {
                            return;
                        }

                        const opt = document.createElement('option');
                        opt.value = p.playerId;
                        const pName = p.name || `CPU ${p.playerId - 1}`;
                        const suspicionText = (p.suspicion !== undefined && p.suspicion !== null) ? ` [疑惑:${p.suspicion}]` : '';
                        opt.textContent = `${pName} (ID: ${p.playerId})${suspicionText}`;
                        selectElem.appendChild(opt);
                        count++;
                    }
                });

                if (count === 0) {
                    const opt = document.createElement('option');
                    opt.value = '';
                    opt.textContent = '対象プレイヤーなし';
                    selectElem.appendChild(opt);
                }
            };

            populate(suspectSelect, true, false);
            populate(fakeTargetSelect, true, false); // 🐺 人狼（騙り）用プルダウン
            populate(daySelect, true, false);
            populate(attackSelect, true, true); // 👈 人狼仲間を除外
            populate(divineSelect, true, false);
            populate(guardSelect, false, false);
        }

        // 📊 疑惑値ランキングを表示するヘルパー関数
        function renderSuspicionRanking(players) {
            const rankingListElem = document.getElementById('suspicionRankingList');
            if (!rankingListElem || !players) return;

            const alivePlayers = players.filter(p => (p.isAlive !== false && p.alive !== false));
            alivePlayers.sort((a, b) => (b.suspicion || 0) - (a.suspicion || 0));

            let html = '<ol style="padding-left: 20px; margin: 0; color: #fff;">';
            alivePlayers.forEach(p => {
                const isMe = p.name === 'あなた' || String(p.playerId) === String(humanPlayerId);
                const nameStr = isMe ? '<span style="color: #ffb703; font-weight: bold;">【あなた】</span>' : p.name;
                const sus = p.suspicion || 0;
                html += `<li style="margin-bottom: 5px;">${nameStr} : <strong>疑惑値 ${sus}</strong></li>`;
            });
            html += '</ol>';
            rankingListElem.innerHTML = html;
        }

        // 📜 朝の議論・全期間ログを表示するヘルパー関数
        function renderMorningLogs(logs) {
            const logListElem = document.getElementById('morningLogList');
            if (!logListElem || !logs) return;

            if (logs.length === 0) {
                logListElem.innerHTML = '<p style="color: #888;">（まだ発言はありません）</p>';
                return;
            }

            let html = '<ul style="list-style-type: none; padding-left: 0; margin: 0;">';
            logs.forEach(log => {
                if (log.startsWith('---')) {
                    html += `<li style="font-weight: bold; color: #ffb703; margin-top: 10px;">${log}</li>`;
                } else {
                    html += `<li style="margin-bottom: 3px; font-size: 0.95em;">${log}</li>`;
                }
            });
            html += '</ul>';
            logListElem.innerHTML = html;

            // 常に最新ログ（一番下）へ自動スクロール 📜
            logListElem.scrollTop = logListElem.scrollHeight;
        }

        // 🏆 最終結果の役職公開表示エリアを描画
        function renderFinalRoles(allPlayerRoles, winnerStatus) {
            const finalArea = document.getElementById('finalRoleResultArea');
            const finalList = document.getElementById('finalRoleList');
            if (!finalArea || !finalList || !allPlayerRoles) return;

            // 🏆 HTML側にある元々の見出し要素（h2）を取得
            const mainHeading = finalArea.querySelector('h2');
            if (mainHeading) {
                // 見出しコンテナを Flexbox で左右分散（見出しを左、バッジを右）に設定
                mainHeading.style.display = 'flex';
                mainHeading.style.justifyContent = 'space-between';
                mainHeading.style.alignItems = 'center';

                const winnerBadge = winnerStatus
                    ? `<span style="color: #ffd700; font-size: 0.85em; border: 1px solid #ffd700; padding: 4px 12px; border-radius: 12px; font-weight: bold;">🏆 ${winnerStatus}</span>`
                    : '';

                // 見出しのテキストと勝利バッジを1行に配置
                mainHeading.innerHTML = `<span>🏆 最終結果 - 全員の役職公開</span>${winnerBadge}`;
            }

            // 📋 テーブル部分のみを動的生成（重複する見出しは作成しない）
            let html = `
    <table class="role-table" style="width: 100%; border-collapse: collapse; margin-top: 10px;">
        <thead>
            <tr style="border-bottom: 1px solid #444; color: #aaa;">
                <th style="padding: 8px; text-align: left;">プレイヤー</th>
                <th style="padding: 8px; text-align: left;">役職</th>
                <th style="padding: 8px; text-align: left;">状態</th>
            </tr>
        </thead>
        <tbody>`;

            allPlayerRoles.forEach(p => {
                const statusBadge = p.isAlive === '生存'
                    ? '<span style="color: #44ff44; font-weight: bold;">生存</span>'
                    : '<span style="color: #ff4444; font-weight: bold;">死亡</span>';

                // 🐺 「人狼」が含まれる場合は赤色ハイライト
                const isWerewolf = p.roleName && p.roleName.includes('人狼');
                const roleStyle = isWerewolf
                    ? 'color: #ff4444; font-weight: bold; background-color: rgba(255, 68, 68, 0.15); padding: 2px 6px; border-radius: 4px;'
                    : 'font-weight: bold;';

                html += `
        <tr style="border-bottom: 1px solid #2a2a3c;">
            <td style="padding: 8px;">${p.name}</td>
            <td style="padding: 8px;"><span style="${roleStyle}">${p.roleName}</span></td>
            <td style="padding: 8px;">${statusBadge}</td>
        </tr>`;
            });

            html += '</tbody></table>';

            finalList.innerHTML = html;
            finalArea.style.display = 'block';
        }

        // 📢 CO（役職名乗り・報告）UIの制御
        function updateCoUI(role, noVictimLastNight) {
            const seerContainer = document.getElementById('seerCoContainer');
            const guardContainer = document.getElementById('guardCoContainer');
            const werewolfFakeContainer = document.getElementById('werewolfFakeContainer');

            if (seerContainer) seerContainer.style.display = 'none';
            if (guardContainer) guardContainer.style.display = 'none';
            if (werewolfFakeContainer) werewolfFakeContainer.style.display = 'none';

            // 🔮 1. 本物の占い師：1ボタンで確定報告
            if (role === 'SEER' || role === 'FORTUNETELLER') {
                if (seerContainer) seerContainer.style.display = 'block';

                // 🛡️ 2. 本物の騎士：犠牲者なしの時のみ護衛成功報告ボタン表示
            } else if (role === 'BODYGUARD' || role === 'HUNTER') {
                if (noVictimLastNight && guardContainer) {
                    guardContainer.style.display = 'block';
                }

                // 🐺 3. 人狼：騙り専用入力ボックス表示
            } else if (role === 'WEREWOLF') {
                if (werewolfFakeContainer) {
                    werewolfFakeContainer.style.display = 'block';
                    if (window.lastPlayersList) {
                        updatePlayerDropdowns(window.lastPlayersList, window.lastWerewolfPartners);
                    }
                }
            }
        }

        // 🔄 status に応じて表示・非表示・データを切り替える関数
        async function updateGameView() {
            try {
                const response = await fetch(`/api/game/status?gameId=${gameId}&humanPlayerId=${humanPlayerId}`);
                if (!response.ok) return;

                const data = await response.json();
                const currentStatus = data.status || 'MORNING';
                const dayCount = data.day || 1;

                // 1. 日付の更新
                const dayInfoElement = document.getElementById('displayDayInfo');
                if (dayInfoElement) {
                    dayInfoElement.textContent = `${dayCount}日目`;
                }

                // 2. 参加プレイヤー情報の取得 👥
                const playersList = data.players || data.playerList || [];
                const myData = playersList.find(p =>
                    String(p.playerId) === String(humanPlayerId) || p.name === 'あなた'
                );

                // 3. 役職の表示 🎭
                let rawRoleName = data.myRoleName;
                if (myData) {
                    if (myData.roleId === 1) rawRoleName = 'WEREWOLF';
                    else if (myData.roleId === 2) rawRoleName = 'VILLAGER';
                    else if (myData.roleId === 3) rawRoleName = 'FORTUNETELLER';
                    else if (myData.roleId === 4) rawRoleName = 'HUNTER';
                }

                if (rawRoleName) {
                    myRoleKey = rawRoleName.toUpperCase();
                    const myRoleElem = document.getElementById('myRoleDisplay');
                    if (myRoleElem) {
                        const japaneseRole = roleNameMap[myRoleKey] || rawRoleName;
                        myRoleElem.textContent = `あなたの役職: ${japaneseRole}`;
                    }
                }

                // 4. 🐺 人狼の仲間表示
                const partnerElem = document.getElementById('werewolfPartnersDisplay');
                if (partnerElem) {
                    if (myRoleKey === 'WEREWOLF') {
                        partnerElem.style.display = 'block';
                        if (data.werewolfPartners && data.werewolfPartners.length > 0) {
                            partnerElem.textContent = `🤝 人狼の仲間: ${data.werewolfPartners.join(', ')}`;
                        } else {
                            partnerElem.textContent = `🤝 人狼の仲間: なし（単独）`;
                        }
                    } else {
                        partnerElem.style.display = 'none';
                    }
                }

                // プレイヤー情報をキャッシュ
                window.lastPlayersList = playersList;
                window.lastWerewolfPartners = data.werewolfPartners || [];

                // 5. プルダウンの更新 👥
                updatePlayerDropdowns(playersList, data.werewolfPartners || []);

                // 6. 📜 朝のログ表示更新
                if (data.morningHistory) {
                    renderMorningLogs(data.morningHistory);
                }

                // 7. ☀️ 翌朝のお知らせ・夜の犠牲者・勝敗結果
                const morningNoticeArea = document.getElementById('morningNoticeArea') || createMorningNoticeArea();
                if (morningNoticeArea) {
                    let noticeContent = '';
                    if (data.myDivineResult) {
                        noticeContent += `<p style="color: #9b59b6; font-weight: bold;">🔮 ${data.myDivineResult}</p>`;
                    }
                    if (lastNightNotice) {
                        noticeContent += `<p style="color: #ff6b6b; font-weight: bold;">🌙 昨夜の出来事: ${lastNightNotice}</p>`;
                    }
                    if (data.winnerStatus && data.winnerStatus !== '（ゲーム継続）') {
                        noticeContent += `<h3 style="color: #ffd700;">🏆 勝敗結果: ${data.winnerStatus}</h3>`;
                    }
                    morningNoticeArea.innerHTML = noticeContent;
                }

                // 8. 自分の生死判定 💀
                let isMyPlayerAlive = true;
                if (myData && (myData.isAlive === false || myData.alive === false)) {
                    isMyPlayerAlive = false;
                }

                const morningSection = document.getElementById('morningSection');
                const daySection = document.getElementById('daySection');
                const nightSection = document.getElementById('nightSection');
                const deadNotice = document.getElementById('deadNotice');

                if (morningSection) morningSection.style.display = 'none';
                if (daySection) daySection.style.display = 'none';
                if (nightSection) nightSection.style.display = 'none';
                if (deadNotice) deadNotice.style.display = 'none';

                // 💀 死亡している場合の制御
                if (!isMyPlayerAlive && currentStatus !== 'FINISHED') {
                    if (deadNotice) {
                        deadNotice.style.display = 'block';
                        deadNotice.innerHTML = `
                            <p style="color: #ff6b6b; font-size: 1.2em; font-weight: bold;">💀 あなたは追放/襲撃により死亡しました。</p>
                            <p class="text-muted">観戦モードです。下のボタンでゲームの結末まで進めることができます。</p>
                            <button id="autoCompleteBtn" class="btn btn-warning" style="margin-top: 10px;">⏩ 勝敗決定までスキップ</button>
                        `;

                        const autoCompleteBtn = document.getElementById('autoCompleteBtn');
                        if (autoCompleteBtn) {
                            autoCompleteBtn.addEventListener('click', async () => {
                                const params = new URLSearchParams();
                                params.append('gameId', gameId);

                                try {
                                    const res = await fetch('/api/game/auto-complete', {
                                        method: 'POST',
                                        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                                        body: params
                                    });
                                    if (res.ok) {
                                        const autoCompleteData = await res.json();

                                        // 💡 勝敗結果（winnerStatus）も渡して描画
                                        if (autoCompleteData.allPlayerRoles) {
                                            renderFinalRoles(autoCompleteData.allPlayerRoles, autoCompleteData.winnerStatus);
                                        }

                                        // 画面全体を最新化
                                        await updateGameView();
                                    } else {
                                        alert('自動進行処理の準備中です');
                                    }
                                } catch (err) {
                                    console.error('自動進行エラー:', err);
                                }
                            });
                        }
                    }
                    return;
                }

                // フェーズ切替 ☀️🌙🏆
                if (currentStatus === 'MORNING' && morningSection) {
                    morningSection.style.display = 'block';
                    updateCoUI(myRoleKey, data.noVictimLastNight);
                } else if (currentStatus === 'DAY' && daySection) {
                    daySection.style.display = 'block';
                    renderSuspicionRanking(playersList);
                } else if (currentStatus === 'NIGHT' && nightSection) {
                    nightSection.style.display = 'block';
                    updateNightActionUI(myRoleKey);
                } else if (currentStatus === 'FINISHED') {
                    const winMsg = data.winnerStatus || 'ゲーム終了';
                    alert(`ゲームが終了しました！\n${winMsg}`);

                    // 💡 勝敗結果（winnerStatus）も渡して描画
                    if (data.allPlayerRoles) {
                        renderFinalRoles(data.allPlayerRoles, data.winnerStatus);
                    }
                }

            } catch (error) {
                console.error('ゲーム状態の取得エラー:', error);
            }
        }

        function createMorningNoticeArea() {
            const morningSection = document.getElementById('morningSection');
            if (!morningSection) return null;

            let area = document.getElementById('morningNoticeArea');
            if (!area) {
                area = document.createElement('div');
                area.id = 'morningNoticeArea';
                area.style.marginBottom = '15px';
                area.style.padding = '10px';
                area.style.backgroundColor = 'rgba(255, 255, 255, 0.1)';
                area.style.borderRadius = '5px';
                morningSection.insertBefore(area, morningSection.firstChild);
            }
            return area;
        }

        function updateNightActionUI(role) {
            const attackContainer = document.getElementById('attackContainer');
            const guardContainer = document.getElementById('guardContainer');
            const divineContainer = document.getElementById('divineContainer');
            const villagerNotice = document.getElementById('villagerNightNotice');

            if (attackContainer) attackContainer.style.display = 'none';
            if (guardContainer) guardContainer.style.display = 'none';
            if (divineContainer) divineContainer.style.display = 'none';
            if (villagerNotice) villagerNotice.style.display = 'none';

            if (role === 'WEREWOLF') {
                if (attackContainer) attackContainer.style.display = 'block';
            } else if (role === 'BODYGUARD' || role === 'HUNTER') {
                if (guardContainer) guardContainer.style.display = 'block';
            } else if (role === 'SEER' || role === 'FORTUNETELLER') {
                if (divineContainer) divineContainer.style.display = 'block';
            } else if (role === 'VILLAGER') {
                if (villagerNotice) villagerNotice.style.display = 'block';
            }
        }

        // 🔮 本物の占い師：1ボタン報告イベント処理
        const seerCoBtn = document.getElementById('seerCoBtn');
        if (seerCoBtn) {
            seerCoBtn.addEventListener('click', async () => {
                const params = new URLSearchParams();
                params.append('gameId', gameId);
                params.append('targetPlayerId', 0);
                params.append('coRole', 'SEER');

                try {
                    const response = await fetch('/api/game/suspect', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                        body: params
                    });

                    if (response.ok) {
                        const data = await response.json();
                        if (data.morningHistory) renderMorningLogs(data.morningHistory);
                        await updateGameView();
                    } else {
                        alert('占い結果の報告に失敗しました。');
                    }
                } catch (err) {
                    console.error('占い報告送信エラー:', err);
                }
            });
        }

        // 🛡️ 本物の騎士：護衛成功報告イベント処理
        const guardCoBtn = document.getElementById('guardCoBtn');
        if (guardCoBtn) {
            guardCoBtn.addEventListener('click', async () => {
                const params = new URLSearchParams();
                params.append('gameId', gameId);
                params.append('targetPlayerId', 0);
                params.append('coRole', 'BODYGUARD');

                try {
                    const response = await fetch('/api/game/suspect', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                        body: params
                    });

                    if (response.ok) {
                        const data = await response.json();
                        if (data.morningHistory) renderMorningLogs(data.morningHistory);
                        await updateGameView();
                    } else {
                        alert('護衛報告の送信に失敗しました。');
                    }
                } catch (err) {
                    console.error('護衛報告送信エラー:', err);
                }
            });
        }

        // 🐺 人狼（騙り）用：切り替えイベント
        const fakeRoleSelect = document.getElementById('fakeRoleSelect');
        const fakeSeerResultWrapper = document.getElementById('fakeSeerResultWrapper');
        if (fakeRoleSelect && fakeSeerResultWrapper) {
            fakeRoleSelect.addEventListener('change', () => {
                if (fakeRoleSelect.value === 'BODYGUARD') {
                    fakeSeerResultWrapper.style.display = 'none';
                } else {
                    fakeSeerResultWrapper.style.display = 'block';
                }
            });
        }

        // 🐺 人狼：偽報告送信イベント処理
        const fakeCoBtn = document.getElementById('fakeCoBtn');
        if (fakeCoBtn) {
            fakeCoBtn.addEventListener('click', async () => {
                const fakeRole = document.getElementById('fakeRoleSelect').value;
                const fakeTargetId = document.getElementById('fakeTargetSelect').value;
                const fakeResult = document.getElementById('fakeResultSelect').value;

                if (!fakeTargetId) {
                    alert('対象プレイヤーを選択してください。');
                    return;
                }

                const params = new URLSearchParams();
                params.append('gameId', gameId);
                params.append('targetPlayerId', 0);
                params.append('coRole', fakeRole);
                params.append('fakeTargetId', fakeTargetId);
                params.append('fakeResult', fakeResult);

                try {
                    const response = await fetch('/api/game/suspect', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                        body: params
                    });

                    if (response.ok) {
                        const data = await response.json();
                        if (data.morningHistory) renderMorningLogs(data.morningHistory);
                        await updateGameView();
                    } else {
                        alert('偽報告の送信に失敗しました。');
                    }
                } catch (err) {
                    console.error('偽報告送信エラー:', err);
                }
            });
        }

        // 🔄 「もう一回やる」ボタン
        const resetGameBtn = document.getElementById('resetGameBtn');
        if (resetGameBtn) {
            resetGameBtn.addEventListener('click', async () => {
                if (!confirm('新しいゲームを開始して役職を再設定しますか？')) return;

                divinedPlayerIds = []; // 🔮 前のゲームの占い履歴をリセット 💡

                try {
                    const params = new URLSearchParams();
                    params.append('cpuCount', '8');

                    const response = await fetch('/api/game/create', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                        body: params
                    });

                    if (!response.ok) throw new Error('ゲーム作成失敗');

                    const gameData = await response.json();
                    window.location.href = `/game.html?gameId=${gameData.gameId}&humanPlayerId=${humanPlayerId}`;

                } catch (error) {
                    console.error('リセットエラー:', error);
                    alert('新しいゲームの作成に失敗しました。');
                }
            });
        }

        // 🤝 朝のプレイヤー対話（疑う / かばう）共通送信処理
        async function sendMorningInteraction(actionType) {
            const suspectTargetSelect = document.getElementById('suspectTargetSelect');
            const targetPlayerId = suspectTargetSelect ? suspectTargetSelect.value : 0;

            if (!targetPlayerId || targetPlayerId === '0') {
                alert('対象のプレイヤーを選択してください。');
                return;
            }

            const params = new URLSearchParams();
            params.append('gameId', gameId);
            params.append('targetPlayerId', targetPlayerId);
            params.append('actionType', actionType); // 👈 "SUSPECT" または "SUPPORT" を送信

            try {
                const response = await fetch('/api/game/suspect', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                    body: params
                });

                if (!response.ok) throw new Error('対話処理エラー');

                const data = await response.json();
                if (data.morningHistory) {
                    renderMorningLogs(data.morningHistory);
                }

                await updateGameView();
            } catch (error) {
                console.error('対話処理通信エラー:', error);
                alert('送信処理に失敗しました。');
            }
        }

        // 🗣️ 朝の疑うボタンイベント
        const suspectBtn = document.getElementById('suspectBtn');
        if (suspectBtn) {
            suspectBtn.addEventListener('click', () => {
                sendMorningInteraction('SUSPECT');
            });
        }

        // 🤝 朝のかばうボタンイベント（新規追加）
        const supportBtn = document.getElementById('supportBtn');
        if (supportBtn) {
            supportBtn.addEventListener('click', () => {
                sendMorningInteraction('SUPPORT');
            });
        }

        // 💬 朝の進行ボタン（会話のみ進行）
        const advanceMorningBtn = document.getElementById('advanceMorningBtn');
        if (advanceMorningBtn) {
            advanceMorningBtn.addEventListener('click', async () => {
                const params = new URLSearchParams();
                params.append('gameId', gameId);

                try {
                    const response = await fetch('/api/game/advance-morning', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                        body: params
                    });

                    if (!response.ok) throw new Error('朝の進行エラー');

                    const data = await response.json();
                    if (data.morningHistory) {
                        renderMorningLogs(data.morningHistory);
                    }

                    await updateGameView();

                } catch (error) {
                    console.error('朝の進行通信エラー:', error);
                    alert('朝の進行に失敗しました。');
                }
            });
        }

        // 🗳️ 昼の投票ボタン
        const dayVoteBtn = document.getElementById('dayVoteBtn');
        if (dayVoteBtn) {
            dayVoteBtn.addEventListener('click', async () => {
                const humanTargetSelect = document.getElementById('humanTargetSelect');
                const humanTargetPlayerIdVal = humanTargetSelect ? humanTargetSelect.value : '';

                const params = new URLSearchParams();
                params.append('gameId', gameId);
                params.append('humanPlayerId', humanPlayerId);
                params.append('humanTargetPlayerId', humanTargetPlayerIdVal);

                try {
                    const response = await fetch('/api/game/day-vote', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                        body: params
                    });

                    const resultText = await response.text();
                    const resultDiv = document.getElementById('dayResult');
                    if (resultDiv) {
                        resultDiv.style.display = 'block';
                        resultDiv.innerText = resultText;
                    }

                    await updateGameView();
                } catch (error) {
                    console.error('昼の通信エラー:', error);
                    alert('昼の処理に失敗しました。');
                }
            });
        }

        // 🌙 夜の行動ボタン
        const nightActionBtn = document.getElementById('nightActionBtn');
        if (nightActionBtn) {
            nightActionBtn.addEventListener('click', async () => {
                const attackTargetSelect = document.getElementById('attackTargetSelect');
                const guardTargetSelect = document.getElementById('guardTargetSelect');
                const divineTargetSelect = document.getElementById('divineTargetSelect');

                let attackTargetId = 0;
                let guardTargetId = 0;
                let divineTargetId = 0;

                if (myRoleKey === 'WEREWOLF' && attackTargetSelect) {
                    attackTargetId = attackTargetSelect.value || 0;
                } else if ((myRoleKey === 'BODYGUARD' || myRoleKey === 'HUNTER') && guardTargetSelect) {
                    guardTargetId = guardTargetSelect.value || 0;
                } else if ((myRoleKey === 'SEER' || myRoleKey === 'FORTUNETELLER') && divineTargetSelect) {
                    divineTargetId = divineTargetSelect.value || 0;

                    // 🔮 占ったプレイヤーのIDを記録（文字列として保存）
                    if (divineTargetId && !divinedPlayerIds.includes(String(divineTargetId))) {
                        divinedPlayerIds.push(String(divineTargetId));
                    }
                }

                const params = new URLSearchParams();
                params.append('gameId', gameId);
                params.append('attackTargetId', attackTargetId);
                params.append('guardTargetId', guardTargetId);
                params.append('divineTargetId', divineTargetId);

                try {
                    const response = await fetch('/api/game/night-action', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                        body: params
                    });

                    if (!response.ok) throw new Error('夜の行動エラー');

                    const data = await response.json();
                    if (data.publicMessage) {
                        lastNightNotice = data.publicMessage;
                    }

                    await updateGameView();
                } catch (error) {
                    console.error('夜の通信エラー:', error);
                    alert('夜の処理に失敗しました。');
                }
            });
        }

        // 画面の初期化実行 🚀
        updateGameView();
    }
});