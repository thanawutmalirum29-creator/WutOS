# Wut Keyboard on Android

Wut Keyboard is an optional Android input method in the WutOS APK. WutHome also declares it for the AOSP build. Android controls which keyboards are active. Installing WutOS leaves your existing keyboard selected.

## เริ่มใช้งาน

1. ไปที่การตั้งค่า WutOS เปิดหน้าแป้นพิมพ์ของ Android และเปิดใช้แป้นพิมพ์ Wut เฉพาะเมื่อไว้ใจแอปที่ติดตั้ง จากนั้นกด **เลือกแป้นพิมพ์** แล้วเลือก Wut
2. แตะรูปโลกเพื่อสลับภาษาไทยและอังกฤษ แตะ **?123** เพื่อพิมพ์ตัวเลข แล้วใช้ปุ่มสัญลักษณ์ที่ตำแหน่งยกแคร่เพื่อสลับหน้าอีกครั้ง
3. กดปุ่มที่รองรับค้างไว้ เช่น **a** หรือ **ๆ** แล้วแตะตัวเลือกที่ปรากฏด้านบน แตะ **×** เพื่อยกเลิก กดปุ่มลบค้างไว้เพื่อลบต่อเนื่อง
4. ใช้ลูกศรซ้ายและขวาเพื่อเลื่อนเคอร์เซอร์ แตะยกแคร่ก่อนกดลูกศรเพื่อเลือกข้อความ แตะยกแคร่สองครั้งเพื่อล็อก แล้วแตะอีกครั้งเพื่อปลด แถบด้านบนมีปุ่มคัดลอก ตัด วาง และเลือกทั้งหมดสำหรับช่องข้อความทั่วไป
5. แตะรูปแถบปรับระดับเพื่อตั้งค่าธีม ความสูง การสั่น และเสียง แตะรูปแป้นพิมพ์เพื่อเลือกแป้นพิมพ์อื่นใน Android

## Use and customize

Choose **Enable Wut Keyboard** in Wut Settings. Enable it in Android only if you trust the installed build. Return to **Choose keyboard** and select Wut Keyboard. Tap the keyboard icon above the keys to switch back. Disable the test keyboard before uninstalling WutOS.

| Control | Behavior |
| --- | --- |
| Globe | Switch between Thai Kedmanee and English. Editors requesting ASCII restrict characters accordingly. |
| **?123** | Open numbers, then switch to symbols with the key in Shift's position. Phone, number and date fields start on the numbers page. |
| Shift | Tap once for one character or one arrow action. Double tap to lock, tap again to release. A mint border marks the locked state. |
| Left and right | Move the cursor or extend the selection with Shift. The editor determines movement through compound characters and bidirectional text. |
| Hold a character | On supported keys, the toolbar becomes a choice strip. Release and tap an alternative or **×** to cancel. Try **a**, **A**, **1**, **ๆ**, or **.**. Dotted circles on combining marks are display guides. |
| Backspace | Delete immediately and repeat while held. A release, a slide off the key, a second finger on the same key or a change of editor stops the repeat. |
| Copy, cut, paste, select all | Use the active editor's Android context menu actions. Paste works with content copied from another app when permitted by Android and the receiving editor. |
| Sliders | Choose System, Light, Dark or AMOLED, select Compact, Standard or Tall, and independently enable sound and vibration. Both feedback options default off and respect device settings. |

## Shared implementation

The native adapter uses the rows, alternates and timing from [keyboard/standard.json](../keyboard/standard.json) via the generated `KeyboardStandard.java`. See [generate.py](../keyboard/generate.py) to regenerate the bindings. English capitals derive from the shared English rows. The toolbar vectors use the original [Wut Browser keyboard paths](https://github.com/thanawutmalirum29-creator/Wut-Browser/blob/c6ac4e9b3a2c8587daf31d696d6ca999cace76d4/app/src/main/assets/cloud/keyboard.js). The Android service uses native controls and `InputConnection`, with no WebView or server dependency.

Android checks the signature-level `BIND_INPUT_METHOD` permission on the caller. The editor stays visible in landscape. Wut Keyboard never requests a text preview, reads clipboard contents, logs keystrokes or stores typed text. It saves only appearance and feedback preferences. The current language remains in memory. Clipboard and select-all commands disappear for password and PIN variations, unknown input classes and editors requesting no personalized learning. The service rechecks these flags on tap. Protection depends on the app marking its fields correctly. Android and the receiving app control information you explicitly enter or copy.

## Verification and limits

Run `scripts/test.sh` at the repository root to check the generated binding, browser row selection, Shift timing, printable ASCII, Thai characters and alternative keys, ASCII restrictions, sizing and sensitive-field rules. The host checks use Android constants at compile time.

For the automated cross-app check, use a fresh, unlocked English emulator with WutOS installed by the [APK smoke test](../BUILD.md). Select its serial with `ANDROID_SERIAL` when needed. Run `bash tests/ime/device/run.sh`. Use `--build-only` to compile, sign and verify the fixture without changing a device.

The script saves the current keyboard choice, enabled list and hardware keyboard setting, then selects Wut Keyboard temporarily. A separately signed editor under another UID checks real English input and a Thai combining mark, sustained delete and cancellation when a second finger touches Backspace. It checks all four clipboard and select-all controls in normal text, their absence in password and PIN fields, the PIN number page and restoration of the normal toolbar. The test uses synthetic input, inspects only the keyboard's accessibility tree and records no field contents. On exit the script removes the fixture, restores settings and verifies them. If the emulator disconnects during cleanup, discard the test profile.

To check the IME on a disposable AVD, use test text only. Enter `Wut` and `ไทย` in one field. Try the hold examples above and confirm the base character does not appear as well. Check typing, selection, external paste, search and repeating delete, including releasing outside the key and switching focus. Confirm clipboard controls disappear in text and number password editors. Rotate, try the three heights in both orientations, change the theme, toggle feedback and reopen the keyboard. Restore the previous IME afterward.

Editors can decline input actions. Compact Thai rows contain up to thirteen columns. Verify key spacing, TalkBack, font scaling, audio and vibration on the target hardware. This version has no autocorrect, swipe typing, emoji panel or clipboard history.
