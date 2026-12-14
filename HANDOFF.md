# ส่งต่องาน · 14 ธันวาคม 2026

ตรวจผลรวม SystemUI หลังรวม main ด้วย bash system/check.sh, bash system/tests/compile_recents.sh และ bash system/tests/check_patches.sh เก็บผล ota-before และ ota-after บน Cuttlefish ตัวเดิมเมื่อมีเครื่องพร้อม สองคำสั่งนี้อ่านสถานะการอัปเดตเท่านั้น

หลังรวม PR 11 ให้รวม main เข้าสาขานี้ ตรวจว่าปุ่ม Recents ของ Wut Home เปิด dev.wut.tasks บน Cuttlefish และทดสอบตาม [คู่มือ](docs/system.md) เก็บ Quickstep ไว้สำหรับ gesture ของ Android

## ระบบจริงบน Cuttlefish · PR 12

ใช้ [ขั้นตอน System Edition](docs/system.md) หลังบูตต้องตรวจค่าเริ่มต้นของ SystemUI และทดสอบแผงแจ้งเตือนกับ Quick Settings เก็บผล `build-ota` และ `verify-ota` เฉพาะ Cuttlefish เครื่องใหม่ ยังไม่มีผลการบูตหรือ OTA บนอุปกรณ์

เริ่มจาก [AGENTS](AGENTS.md), [สถานะพร้อมหลักฐาน](PROJECT_STATE.md), [ปัญหา](KNOWN_ISSUES.md) และ [งานถัดไป](NEXT_TASKS.md) ตรวจสถานะทั้งสองคลังและผล CI ที่ SHA ปัจจุบันก่อนรันงานซ้ำ ดู [ประวัติการทดสอบก่อนรวม PR 4](https://github.com/thanawutmalirum29-creator/WutOS/blob/37fb55aeb3d1db2debd2bf63d8f7ed26b8da7d7c/HANDOFF.md) เมื่อต้องวิเคราะห์บั๊กเดิม

## ไฟล์เผยแพร่และการลงนาม

[0.1.1 Developer Preview 1](https://github.com/thanawutmalirum29-creator/WutOS/releases/tag/v0.1.1-dev.1) เผยแพร่จาก `37fb55a` แล้ว ตรวจไฟล์สาธารณะและ checksum ตรงกับ APK ที่ผ่าน CI รวมถึงตรวจภาพ 9 ภาพจากงานเดียวกัน ห้ามเผยแพร่ทับแท็กเดิม กุญแจทดสอบต่างจาก Alpha และรุ่นถาวร จึงติดตั้งทับกันไม่ได้ เปลี่ยน Home และแป้นพิมพ์กลับก่อนถอน WutOS ข้อมูลใน WutOS จะหาย ไม่ต้องถอน Wut Browser

ผู้พัฒนาเลือกเตรียมกุญแจสำหรับรุ่นถัดไป **ยังไม่มีการสร้างกุญแจถาวร** ให้เจ้าของสร้างและทดสอบกู้คืนบนเครื่องที่ควบคุมได้ตาม [คู่มือภาษาไทย](docs/signing.md) จำกัด Environment `wutos-signing` ไว้ที่ main เท่านั้น ห้ามส่งกุญแจหรือรหัสผ่านในแชต ห้ามใช้กุญแจทดสอบแทน เมื่อพร้อมจริงให้ปฏิบัติตาม [BUILD](BUILD.md) การกรอก version ใน APK Edition บน main เป็นคำสั่งเผยแพร่สาธารณะ เว้นว่างไว้เมื่อต้องการทดสอบอย่างเดียว

## WutOS 0.2.0 บิลด์ 3 อยู่ระหว่างพัฒนา

ซอร์ส APK และ System Edition หลังรวม PR 4–9 ที่ `5348c94` ตรวจ [ผลล่าสุด](PROJECT_STATE.md) ก่อนเริ่มงานถัดไป ผล PR 8 บน API 35 ครอบคลุมภาษาไทยในโฟลเดอร์ใหญ่ การเริ่มวัดเฟรมใหม่ การรอข้อมูลรุ่นเมื่อโควตาหมด และการคืนค่า IME แล้ว งานถัดไปต้องใช้เครื่องช้า แท็บเล็ต TalkBack และการสลับเครือข่ายจริง ดู [QA](docs/qa.md)

Wut Browser แยกคลัง รุ่นเสถียร v0.2.0 code 11 ยังไม่มีตัวรับลิงก์ทั่วไป [PR 25](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25) รวมเข้า main แล้ว รอไฟล์ทางการที่ใช้กุญแจเดิมและมีเลขบิลด์สูงกว่า 11 ก่อนทดสอบบทบาท default และลิงก์จากแอปอื่น การอัปเกรดจาก v0.1.9 รักษาภาษาอังกฤษ รหัสแอป และเวลาติดตั้งเดิมได้ ยังไม่ได้ยืนยันบุ๊กมาร์ก ประวัติ หรือเซสชัน Cloud ห้ามใช้บัญชีจริง

ตรวจแป้นผ่าน `python3 keyboard/generate.py --check --browser ../Wut-Browser` เมื่อต้นทางเปลี่ยน [CI](.github/workflows/browser.yml) อ่านไฟล์ที่สร้างจาก main ของ Browser มาตรวจเป็นข้อมูลเท่านั้น การติดตั้งและการนำเข้า AOSP ต้องใช้ stable APK ที่ผ่าน [ตัวตรวจ](scripts/browser-release.py) หากแก้ผังให้เพิ่มเลขรุ่น [มาตรฐานกลาง](keyboard/standard.json) และสร้าง bindings ทั้งสองคลังใหม่ตาม [คู่มือ](keyboard/README.md)

## System Edition

เครื่องพัฒนานี้ไม่ผ่าน preflight ด้านดิสก์ RAM และ KVM ตรวจพบเฉพาะผลบนโฮสต์และการซิงก์โครงการ WutOS เท่านั้น ใช้เครื่องแยก Linux x86_64 ที่มี KVM, RAM อย่างน้อย 64 GB และพื้นที่ว่างอย่างน้อย 400 GB ทำตาม [คู่มือ Cuttlefish](docs/system.md) จาก checkout ที่เผยแพร่แล้ว เก็บ manifest และไฟล์ `.repo/wutos-build.sha256` คู่กับผล build

หลังบูต ใช้ `bash system/cuttlefish.sh verify-boot "$AOSP" "$SERIAL"` ก่อนเปลี่ยนบทบาทใด ๆ ตรวจ IME แยกด้วย `CHECK_INITIAL_IME=1` เมื่อปลดล็อกครั้งแรก รอ Browser ที่รองรับก่อนตรวจ `CHECK_INITIAL_BROWSER=1` แล้วจึงรัน smoke บนเครื่องเสมือนทิ้งได้ ทดสอบการเลือกของผู้ใช้หลังบูตซ้ำ ห้ามใช้ไฟล์นี้กับโทรศัพท์จริง
