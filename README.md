# akrplay

Android app with games you play against Claude. First game: chess.

- Look: white/black + lavender `#A67DF3`, nothing else.
- Claude plays through the AKRM MCP tools `game_list`, `game_state` and `game_move`.
- Game logic and legal-move checks live in the AKRM worker (`/game/*` API). The app only draws the board.

Build: push to a `claude/**` branch, CI builds the APK (artifact `akrplay-apk`).
