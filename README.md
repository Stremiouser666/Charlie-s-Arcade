# Charlie's Arcade

A lightweight, offline Android Java arcade game for the Zeus Browser Easter egg and Fire TV testing.

## Controls
- D-pad Left / Right: move Charlie
- OK / Enter / Space: fire
- Back: exit the arcade Activity
- OK after Game Over: restart

## Existing game features retained
- Charlie the cat fighting dog-themed invaders
- Landscape, fullscreen Canvas-drawn arcade presentation
- Easy / Medium / Hard difficulty selection
- Enemy formations and movement patterns, including dive bombers
- Alpha Hound boss variants and later dual-boss encounters
- Cat-themed shields, yarn overcharge, bonus bones, bonus mouse and parachute-cat rewards
- Score, high score and saved Top-10 leaderboard
- Sound effects and mute setting
- No internet permission, network dependency, game engine or large external art/audio assets

## Improvements in this update
- Starting lives are now Easy: 5, Medium: 4, Hard: 3.
- All difficulties have a gentler opening across the first three waves. Enemy movement, descent and incoming shots build up gradually rather than starting at full pace.
- Every fourth non-boss wave is a special **Kennel Riot** challenge using the dive-bomber movement pattern.
- Battlefield colours subtly change as the player reaches later five-wave sectors.
- Alpha Hound bosses have a lightweight animated neon halo, combining the existing cartoon style with the requested neon arcade look.
- Three cheat sequences are available during gameplay. Only one cheat can be activated per wave:
  - Extra lives: Up, Up, Down, Down, Left, Right
  - Cat shield: Left, Right, Left, Right
  - Yarn overcharge: Down, Up, Down, Up

## Open in CodeAssist
Open this folder as an Android/Gradle project. It uses Java, Android Views and minSdk 28.
The app is standalone for testing. For Zeus integration, move `ArcadeView.java` and `ArcadeActivity.java`
into the matching Zeus package/module, then launch `ArcadeActivity` from the About-screen Easter egg.
Keep it isolated from browser/WebView code.

## Testing notes
The source was updated while retaining the existing Activity and D-pad control handling. This environment does not have the Android SDK / Gradle build setup needed to produce and verify a Fire TV APK. Please open the project in CodeAssist, build it, and test the first three waves on the JVC Fire TV before treating this update as final.

## Next upgrade work
The broader agreed direction also includes further dog enemy types and personalities, more special-wave variants, additional weapon and reward types, unlockable secrets/cat appearances, a recurring rival, and more elaborate boss/challenge presentation. Those are best added in controlled follow-up stages after this balance and control update has been tested on the TV, so existing gameplay is not accidentally damaged.
