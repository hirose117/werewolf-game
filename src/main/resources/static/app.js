document.addEventListener('DOMContentLoaded', () => {

    // =============================================================
    // ⚙️ 1. 設定画面（CPU人数選択・ゲーム作成）用処理
    // =============================================================
    const gameStartForm = document.getElementById('gameStartForm'); // HTMLのフォームID

    if (gameStartForm) {
        gameStartForm.addEventListener('submit', async (e) => {
            // ページのリロード（デフォルトの送信挙動）を強力に防止！
            e.preventDefault();

            // 画面で選択された値を取得
            const userIdElem = document.getElementById('userId');
            const cpuCountElem = document.getElementById('cpuCount');

            const userId = userIdElem ? userIdElem.value : 1;
            const cpuCount = cpuCountElem ? cpuCountElem.value : 5;

            const params = new URLSearchParams();
            params.append('cpuCount', cpuCount);
            params.append('humanPlayerId', userId);

            try {
                // 1. ゲーム作成APIを呼び出し
                const response = await fetch('/api/game/create', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                    body: params
                });

                if (!response.ok) {
                    throw new Error('ゲーム作成レスポンスエラー');
                }

                const gameData = await response.json(); // 作成されたGameオブジェクトを取得

                // 2. 作成された gameId と humanPlayerId を持ってゲーム画面へ遷移！
                window.location.href = `/game.html?gameId=${gameData.gameId}&humanPlayerId=${userId}`;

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

    // game.html (プレイ画面) に居る場合のみ実行
    if (displayGameIdElem) {
        const urlParams = new URLSearchParams(window.location.search);
        const gameId = urlParams.get('gameId') || 1;
        const humanPlayerId = urlParams.get('humanPlayerId') || 1;

        displayGameIdElem.textContent = gameId;

        // 🔄 status に応じて表示・非表示を切り替える関数
        async function updateGameView() {
            try {
                const response = await fetch(`/api/game/status?gameId=${gameId}&humanPlayerId=${humanPlayerId}`);
                if (!response.ok) return;

                const data = await response.json();
                const currentStatus = data.status || 'MORNING';
                const dayCount = data.day || 1;

                const dayInfoElement = document.getElementById('displayDayInfo');
                if (dayInfoElement) {
                    dayInfoElement.textContent = `${dayCount}日目`;
                }

                const morningSection = document.getElementById('morningSection');
                const daySection = document.getElementById('daySection');
                const nightSection = document.getElementById('nightSection');

                // 一旦すべて非表示
                if (morningSection) morningSection.style.display = 'none';
                if (daySection) daySection.style.display = 'none';
                if (nightSection) nightSection.style.display = 'none';

                // status に合わせて必要なフェーズだけを表示
                if (currentStatus === 'MORNING' && morningSection) {
                    morningSection.style.display = 'block';
                } else if (currentStatus === 'DAY' && daySection) {
                    daySection.style.display = 'block';
                } else if (currentStatus === 'NIGHT' && nightSection) {
                    nightSection.style.display = 'block';
                } else if (currentStatus === 'FINISHED') {
                    alert('ゲームが終了しました！');
                }

            } catch (error) {
                console.error('ゲーム状態の取得エラー:', error);
            }
        }

        // ☀️ 朝のミーティング進行ボタン
        const advanceMorningBtn = document.getElementById('advanceMorningBtn');
        if (advanceMorningBtn) {
            advanceMorningBtn.addEventListener('click', async () => {
                try {
                    await fetch(`/api/game/advance-morning?gameId=${gameId}`, { method: 'POST' });
                    await updateGameView();
                } catch (error) {
                    console.error('朝の進行エラー:', error);
                }
            });
        }

        // ☀️ 昼の投票ボタン
        const dayVoteBtn = document.getElementById('dayVoteBtn');
        if (dayVoteBtn) {
            dayVoteBtn.addEventListener('click', async () => {
                const humanPlayerIdElem = document.getElementById('humanPlayerId');
                const humanTargetPlayerIdElem = document.getElementById('humanTargetPlayerId');

                const humanPlayerIdVal = humanPlayerIdElem ? humanPlayerIdElem.value : humanPlayerId;
                const humanTargetPlayerIdVal = humanTargetPlayerIdElem ? humanTargetPlayerIdElem.value : '';

                const params = new URLSearchParams();
                params.append('gameId', gameId);
                params.append('humanPlayerId', humanPlayerIdVal);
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
                const attackTargetIdElem = document.getElementById('attackTargetId');
                const guardTargetIdElem = document.getElementById('guardTargetId');
                const divineTargetIdElem = document.getElementById('divineTargetId');

                const attackTargetId = attackTargetIdElem ? attackTargetIdElem.value : 0;
                const guardTargetId = guardTargetIdElem ? guardTargetIdElem.value : 0;
                const divineTargetId = divineTargetIdElem ? divineTargetIdElem.value : 0;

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

                    const data = await response.json();
                    const resultDiv = document.getElementById('nightResult');
                    if (resultDiv) {
                        resultDiv.style.display = 'block';

                        let message = '';
                        if (data.divineResult) message += `🔮 【占い結果】 ${data.divineResult}\n`;
                        if (data.publicMessage) message += `📢 【朝のお知らせ】 ${data.publicMessage}\n`;
                        if (data.winnerStatus) message += `🏆 【状態】 ${data.winnerStatus}`;

                        resultDiv.innerText = message;
                    }

                    await updateGameView();
                } catch (error) {
                    console.error('夜の通信エラー:', error);
                    alert('夜の処理に失敗しました。');
                }
            });
        }

        // プレイ画面初期化時に最新状態を表示
        updateGameView();
    }
});