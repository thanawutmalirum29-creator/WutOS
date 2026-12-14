# ส่งต่องาน · 14 ธันวาคม 2026

## WutOS 0.2.0 บิลด์ 3 · รอการตรวจรุ่น Stable

รวม [PR 11](https://github.com/thanawutmalirum29-creator/WutOS/pull/11) ที่ [b7a3e0e](https://github.com/thanawutmalirum29-creator/WutOS/commit/b7a3e0e2bf2f8c8f3ba06d16b9408e21de449234) จาก 4522e4e แล้ว [APK Edition บน API 35](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49273302728/job/151597416830) ผ่านการแจ้งเตือนแบบสมัครใจ การปฏิเสธสิทธิ์ การยกเลิกงานรายวันและการไม่แจ้งซ้ำ Android ปฏิเสธ APK ที่ใช้คนละกุญแจและเก็บข้อมูลเดิม จากนั้นติดตั้งทับ 0.1.1 → 0.2.0 ด้วยกุญแจทดสอบเดียวกัน และอัปเดตตัวเองผ่านหน้าต่างยืนยันของ Android เป็น 0.2.1 จำลอง ตรวจ SHA-256, session หลังโปรเซสเริ่มใหม่ เลขบิลด์ ลายเซ็นและข้อมูลตัวอย่างผ่านทั้งสองช่วง รวม UID และ firstInstallTime ดู [วิธีทดสอบ](tests/upgrade/README.md) ไม่มีการเผยแพร่ 0.2.1

[Browser CI](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49273302759) ทดสอบกับแพ็กเกจทางการแยกจาก WutOS อัปเกรด 0.1.9 → 0.2.0 ผ่านพร้อมภาษาอังกฤษ รหัสแอป และเวลาติดตั้งเดิม งานติดตั้งใหม่ครั้งแรกติดโควตา GitHub ดูภาพ missing-target ใน attempt 1 รันซ้ำเฉพาะ [งานติดตั้งใหม่](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49273302759/job/151600215093) ผ่านการยกเลิกก่อนให้สิทธิ์และยกเลิกใน Android จึงติดตั้งจนสำเร็จ ไฟล์ตรงกับ SHA-256 ของรุ่นทางการ

Android 8 x86 จำลองแบบซอฟต์แวร์ที่ 1cc5933 ผ่านการติดตั้งทับ 0.1.1 → 0.2.0 และการใช้ Control Center, Recents, Back, Home และหน้าจอตัวอย่างรวมจุดตัด 15% รันส่วนที่เหลือต่อจาก Recents หลังนำการถ่ายภาพหน้าต่าง FLAG_SECURE ออกจากชุดทดสอบ โค้ดแอปตรงกับ 4522e4e การตรวจสำรองการตั้งค่าด้วย `bash tests/tools/device/run.sh` ผ่านและปฏิเสธแพ็กเกจอื่นได้ จอจำลอง 1080 × 800 ที่ 160 dpi และ font_scale 1.35 ผ่านการเปิดแผงและการปิดบันทึกประวัติ เมื่อกลับเข้า Recents ยังคงปิดอยู่และเปิดใหม่ได้ เปลี่ยนขนาดจอกลับแล้ว การเรียก am start -W ตอนปรับขนาดครั้งแรกหมดเวลาแม้ Home แสดงอยู่ จึงตรวจผ่าน UI Automator โดยไม่รอผลจาก -W ในรอบจอกว้าง

## การรวม System Edition

[PR 12](https://github.com/thanawutmalirum29-creator/WutOS/pull/12) ต่อจาก b548221 ซึ่งผ่าน [System](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49272559136) และ [APK](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49272559124) แล้ว เพิ่มการยืนยันชื่อแพ็กเกจก่อนลบงานเดียว และคำสั่ง verify-recents ใน [คู่มือ](docs/system.md) จากนั้นรวมฐาน PR 11 ตรวจผล System Edition และ APK Edition ที่ HEAD ล่าสุดใน PR 12 ก่อนสั่งรันใหม่

`bash system/check.sh` และ `bash system/tests/compile_recents.sh` ผ่านบนโฮสต์ รวมรายการงานจำลองที่เลขเปลี่ยน ซ้ำและผิดผู้ใช้ การทดสอบบน Cuttlefish ยังไม่เกิดขึ้น ต้องมี Linux x86_64 พร้อม KVM, RAM 64 GB และพื้นที่ว่าง 400 GB ตรวจ Soong, SystemUI, Quickstep, WutTasks และ OTA บนเครื่องนั้นแยกกัน

เริ่มจาก [AGENTS](AGENTS.md), [สถานะพร้อมหลักฐาน](PROJECT_STATE.md), [ปัญหา](KNOWN_ISSUES.md) และ [งานถัดไป](NEXT_TASKS.md) ตรวจสถานะทั้งสองคลังและผล CI ที่ SHA ปัจจุบันก่อนรันงานซ้ำ ดู [ประวัติการทดสอบก่อนรวม PR 4](https://github.com/thanawutmalirum29-creator/WutOS/blob/37fb55aeb3d1db2debd2bf63d8f7ed26b8da7d7c/HANDOFF.md) เมื่อต้องวิเคราะห์บั๊กเดิม

## ไฟล์เผยแพร่และการลงนาม

[0.1.1 Developer Preview 1](https://github.com/thanawutmalirum29-creator/WutOS/releases/tag/v0.1.1-dev.1) เผยแพร่จาก `37fb55a` แล้ว ตรวจไฟล์สาธารณะและ checksum ตรงกับ APK ที่ผ่าน CI รวมถึงตรวจภาพ 9 ภาพจากงานเดียวกัน ห้ามเผยแพร่ทับแท็กเดิม กุญแจทดสอบต่างจาก Alpha และรุ่นถาวร จึงติดตั้งทับกันไม่ได้ เปลี่ยน Home และแป้นพิมพ์กลับก่อนถอน WutOS ข้อมูลใน WutOS จะหาย ไม่ต้องถอน Wut Browser

**ยังยืนยันกุญแจถาวรไม่ได้** ตรวจชื่อไฟล์และประวัติ Git แล้ว ไม่พบกุญแจในพื้นที่งาน GitHub คืน Environments 0 รายการ แต่การอ่านชื่อ Secrets และ Variables ระดับคลังถูกปฏิเสธ (HTTP 403) ให้เจ้าของรัน `python3 scripts/release-key.py audit` ตรวจสำเนาออฟไลน์และทดสอบกู้คืนบนเครื่องที่ควบคุมได้ตาม [คู่มือภาษาไทย](docs/signing.md) จำกัด Environment `wutos-signing` ไว้ที่ main เท่านั้น ห้ามส่งกุญแจหรือรหัสผ่านในแชต ห้ามใช้กุญแจทดสอบแทน เมื่อพร้อมจริงให้ปฏิบัติตาม [BUILD](BUILD.md) การกรอก version ใน APK Edition บน main เป็นคำสั่งเผยแพร่สาธารณะ เว้นว่างไว้เมื่อต้องการทดสอบอย่างเดียว

## WutOS 0.2.0 บิลด์ 3 อยู่ระหว่างพัฒนา

ตรวจ [ผลล่าสุด](PROJECT_STATE.md) ก่อนเริ่มงานถัดไป ผล PR 8 บน API 35 ครอบคลุมภาษาไทยในโฟลเดอร์ใหญ่ การเริ่มวัดเฟรมใหม่ การรอข้อมูลรุ่นเมื่อโควตาหมด และการคืนค่า IME แล้ว งานถัดไปต้องใช้เครื่องช้า แท็บเล็ต TalkBack และการสลับเครือข่ายจริง ดู [QA](docs/qa.md)

Wut Browser แยกคลัง รุ่นเสถียร v0.2.0 code 11 ยังไม่มีตัวรับลิงก์ทั่วไป [PR 25](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25) รวมเข้า main แล้ว รอไฟล์ทางการที่ใช้กุญแจเดิมและมีเลขบิลด์สูงกว่า 11 ก่อนทดสอบบทบาท default และลิงก์จากแอปอื่น การอัปเกรดจาก v0.1.9 รักษาภาษาอังกฤษ รหัสแอป และเวลาติดตั้งเดิมได้ ยังไม่ได้ยืนยันบุ๊กมาร์ก ประวัติ หรือเซสชัน Cloud ห้ามใช้บัญชีจริง

ตรวจแป้นผ่าน `python3 keyboard/generate.py --check --browser ../Wut-Browser` เมื่อต้นทางเปลี่ยน [CI](.github/workflows/browser.yml) อ่านไฟล์ที่สร้างจาก main ของ Browser มาตรวจเป็นข้อมูลเท่านั้น การติดตั้งและการนำเข้า AOSP ต้องใช้ stable APK ที่ผ่าน [ตัวตรวจ](scripts/browser-release.py) หากแก้ผังให้เพิ่มเลขรุ่น [มาตรฐานกลาง](keyboard/standard.json) และสร้าง bindings ทั้งสองคลังใหม่ตาม [คู่มือ](keyboard/README.md)

## System Edition

เครื่องพัฒนานี้ไม่ผ่าน preflight ด้านดิสก์ RAM และ KVM ตรวจพบเฉพาะผลบนโฮสต์และการซิงก์โครงการ WutOS เท่านั้น ใช้เครื่องแยก Linux x86_64 ที่มี KVM, RAM อย่างน้อย 64 GB และพื้นที่ว่างอย่างน้อย 400 GB ทำตาม [คู่มือ Cuttlefish](docs/system.md) จาก checkout ที่เผยแพร่แล้ว เก็บ manifest และไฟล์ `.repo/wutos-build.sha256` คู่กับผล build

หลังบูต ใช้ `bash system/cuttlefish.sh verify-boot "$AOSP" "$SERIAL"` ก่อนเปลี่ยนบทบาทใด ๆ ตรวจ IME แยกด้วย `CHECK_INITIAL_IME=1` เมื่อปลดล็อกครั้งแรก รอ Browser ที่รองรับก่อนตรวจ `CHECK_INITIAL_BROWSER=1` แล้วจึงรัน smoke บนเครื่องเสมือนทิ้งได้ ทดสอบการเลือกของผู้ใช้หลังบูตซ้ำ ห้ามใช้ไฟล์นี้กับโทรศัพท์จริง

หลังเริ่มใช้ Home บนเครื่องจำลองภาษาอังกฤษที่ปลดล็อก ให้รัน `bash system/cuttlefish.sh verify-recents "$AOSP" "$SERIAL"` เพื่อตรวจการสลับ Task และการยกเลิกลบ จากนั้นใช้แอปตัวอย่างตรวจการยืนยันลบและการแยกโปรไฟล์ ตรวจแผง SystemUI และการตั้งค่าหลังรีบูตด้วยสคริปต์ smoke แยกกัน

ตรวจ `build-ota` และ `verify-ota` สำหรับ Virtual A/B เฉพาะ Cuttlefish เท่านั้น `ota-before` และ `ota-after` อ่านสถานะรอบการทดลอง update_engine ที่ผู้ทดสอบควบคุมเอง ดู [ขั้นตอนและข้อจำกัด](docs/system.md) เก็บหลักฐานบูตสล็อตใหม่ สถานะ snapshot merge การกู้คืนและ rollback แยกจากผลทดสอบบนโฮสต์
