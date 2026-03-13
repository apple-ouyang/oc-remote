# Known Issues

Track open terminal bugs here. Remove items once they are fixed and verified on device.

---

## Open

- Local runtime start gets stuck in `Starting` and then fails when Termux `allow-external-apps` is disabled. Root cause: Termux rejects `RunCommandService` until user enables `allow-external-apps = true` in `~/.termux/termux.properties` and fully restarts Termux. Pointer: `app/src/main/kotlin/dev/minios/ocremote/ui/screens/home/HomeViewModel.kt`.

## Resolved

- After installing the `oh-my-opencode` plugin, running `/init-deep` on mobile used to crash the app immediately, and reopening the same session would keep crashing until the conversation ended. Root cause: the upstream markdown syntax highlighter could emit reversed span ranges for fenced code blocks, which caused Compose `AnnotatedString` rendering to throw `IllegalArgumentException("Reversed range is not supported")`. Fixed by routing chat markdown code fences through a local safe highlighter that drops invalid ranges and falls back to plain code text when highlighting fails. Pointers: `app/src/main/kotlin/dev/minios/ocremote/ui/screens/chat/ChatScreen.kt`, `app/src/main/kotlin/dev/minios/ocremote/ui/screens/chat/SafeMarkdownHighlighting.kt`.
