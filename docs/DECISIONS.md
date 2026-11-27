# M0 architecture decisions

| Decision | Implementation consequence |
|---|---|
| Android client, containerized Brain, browser Console | Ship one default Compose service with the built Console inside it. A native APK supplies the phone experience. |
| Current-screen grounding | Targets carry a temporary element ID and source snapshot ID. Phone rendering rechecks both. Later screenshot fallback must retain this contract. |
| The person acts | Guidance points and explains. Android app controls respond to the user's own taps. |
| Speech cascade | Isolate speech recognition, structured planning and speech synthesis so each can be measured per language. Device speech is the first candidate. |
| Configurable model | Keep secrets on the Brain. A supplied credential alone cannot make M0 claim live guidance. M1 evaluates available providers and M2 implements the selected adapter. |
| Privacy | Capture starts only within a consented future session. Sensitive screens pause before transmission. Screenshots and recording default off. M0 requests neither phone permission. |
| Independent reviewer setup | Docker runs the web and Brain components. Emulator or hardware runs Android separately. |
| Android accessibility declaration | M0 has no accessibility service. M1 will evaluate it as an ordinary service with disclosure and explicit user enablement. |
| General planning | Recorded or synthetic review examples live under protocol or demo assets. M2 uses current controls, goal and observation, keeping demo routes out of the planner. |

The foundation uses a warm paper background, forest-green controls, a green waveform mark and serif display type. Device and browser system fonts allow offline rendering and native-script fallback. APK supports API 30 and up. This milestone targets and verifies the installed SDK 36 emulator and JDK 17 toolchain. Review the current distribution requirements before a store release. [Android toolchain compatibility](https://developer.android.com/build/releases/agp-8-13-0-release-notes)
