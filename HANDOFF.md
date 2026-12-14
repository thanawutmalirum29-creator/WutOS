# ส่งต่องาน · 14 ธันวาคม 2026

ตรวจงาน android ที่ HEAD ใหม่ก่อนรันซ้ำ ค้นหา Self-update denied, allowed, confirm และ Retained ใน [ขั้นตอนติดตั้งทับ](tests/upgrade/README.md) รุ่นถัดไปสร้างในพื้นที่ทดสอบเท่านั้น การออก Stable ยังรอเจ้าของตรวจและสำรองกุญแจ จากนั้นตั้งค่า Environment ตาม [คู่มือ](docs/signing.md)

เริ่มจากผล APK Edition ของ HEAD ล่าสุด ตรวจว่ามีทั้ง Seeded และ Retained ใน log งาน android ก่อนนับผลติดตั้งทับ [รายละเอียด](tests/upgrade/README.md) ตรวจ check_recents ใน scripts/smoke.py หลังรวม UI กับ HomeModel.History และทดสอบการแจ้งเตือนต่อ

## APK Edition · PR 11

ตรวจ [สำรองการตั้งค่า](docs/settings-backup.md) และ [แผงควบคุม](docs/control.md) บน AVD โดยใช้ `bash tests/tools/device/run.sh` และ `python3 scripts/smoke.py build/WutOS.apk` ตามลำดับ รัน `bash tests/upgrade/run.sh --device` บน emulator ว่างก่อนติดตั้งแอปอื่นเพื่อทดสอบการเก็บข้อมูลข้ามรุ่น ชุดทดสอบสร้างใหม่จากซอร์สทั้งคู่และใช้ใบรับรองทดสอบเดียวกัน รุ่น 0.1.1 ที่แจกไปแล้วไม่มีปุ่มส่งออก

เริ่มจาก [AGENTS](AGENTS.md), [สถานะพร้อมหลักฐาน](PROJECT_STATE.md), [ปัญหา](KNOWN_ISSUES.md) และ [งานถัดไป](NEXT_TASKS.md) ตรวจสถานะทั้งสองคลังและผล CI ที่ SHA ปัจจุบันก่อนรันงานซ้ำ ดู [ประวัติการทดสอบก่อนรวม PR 4](https://github.com/thanawutmalirum29-creator/WutOS/blob/37fb55aeb3d1db2debd2bf63d8f7ed26b8da7d7c/HANDOFF.md) เมื่อต้องวิเคราะห์บั๊กเดิม

## ไฟล์เผยแพร่และการลงนาม

[0.1.1 Developer Preview 1](https://github.com/thanawutmalirum29-creator/WutOS/releases/tag/v0.1.1-dev.1) เผยแพร่จาก `37fb55a` แล้ว ตรวจไฟล์สาธารณะและ checksum ตรงกับ APK ที่ผ่าน CI รวมถึงตรวจภาพ 9 ภาพจากงานเดียวกัน ห้ามเผยแพร่ทับแท็กเดิม กุญแจทดสอบต่างจาก Alpha และรุ่นถาวร จึงติดตั้งทับกันไม่ได้ เปลี่ยน Home และแป้นพิมพ์กลับก่อนถอน WutOS ข้อมูลใน WutOS จะหาย ไม่ต้องถอน Wut Browser

**ยังยืนยันกุญแจถาวรไม่ได้** ตรวจชื่อไฟล์และประวัติ Git แล้ว ไม่พบกุญแจในพื้นที่งาน GitHub คืน Environments 0 รายการ แต่การอ่านชื่อ Secrets และ Variables ระดับคลังถูกปฏิเสธ (HTTP 403) ให้เจ้าของรัน `python3 scripts/release-key.py audit` ตรวจสำเนาออฟไลน์และทดสอบกู้คืนบนเครื่องที่ควบคุมได้ตาม [คู่มือภาษาไทย](docs/signing.md) จำกัด Environment `wutos-signing` ไว้ที่ main เท่านั้น ห้ามส่งกุญแจหรือรหัสผ่านในแชต ห้ามใช้กุญแจทดสอบแทน เมื่อพร้อมจริงให้ปฏิบัติตาม [BUILD](BUILD.md) การกรอก version ใน APK Edition บน main เป็นคำสั่งเผยแพร่สาธารณะ เว้นว่างไว้เมื่อต้องการทดสอบอย่างเดียว

## WutOS 0.2.0 บิลด์ 3 อยู่ระหว่างพัฒนา

ซอร์ส APK และ System Edition หลังรวม PR 4–9 ที่ `5348c94` ตรวจ [ผลล่าสุด](PROJECT_STATE.md) ก่อนเริ่มงานถัดไป ผล PR 8 บน API 35 ครอบคลุมภาษาไทยในโฟลเดอร์ใหญ่ การเริ่มวัดเฟรมใหม่ การรอข้อมูลรุ่นเมื่อโควตาหมด และการคืนค่า IME แล้ว งานถัดไปต้องใช้เครื่องช้า แท็บเล็ต TalkBack และการสลับเครือข่ายจริง ดู [QA](docs/qa.md)

Wut Browser แยกคลัง รุ่นเสถียร v0.2.0 code 11 ยังไม่มีตัวรับลิงก์ทั่วไป [PR 25](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25) รวมเข้า main แล้ว รอไฟล์ทางการที่ใช้กุญแจเดิมและมีเลขบิลด์สูงกว่า 11 ก่อนทดสอบบทบาท default และลิงก์จากแอปอื่น การอัปเกรดจาก v0.1.9 รักษาภาษาอังกฤษ รหัสแอป และเวลาติดตั้งเดิมได้ ยังไม่ได้ยืนยันบุ๊กมาร์ก ประวัติ หรือเซสชัน Cloud ห้ามใช้บัญชีจริง

ตรวจแป้นผ่าน `python3 keyboard/generate.py --check --browser ../Wut-Browser` เมื่อต้นทางเปลี่ยน [CI](.github/workflows/browser.yml) อ่านไฟล์ที่สร้างจาก main ของ Browser มาตรวจเป็นข้อมูลเท่านั้น การติดตั้งและการนำเข้า AOSP ต้องใช้ stable APK ที่ผ่าน [ตัวตรวจ](scripts/browser-release.py) หากแก้ผังให้เพิ่มเลขรุ่น [มาตรฐานกลาง](keyboard/standard.json) และสร้าง bindings ทั้งสองคลังใหม่ตาม [คู่มือ](keyboard/README.md)

## System Edition

เครื่องพัฒนานี้ไม่ผ่าน preflight ด้านดิสก์ RAM และ KVM ตรวจพบเฉพาะผลบนโฮสต์และการซิงก์โครงการ WutOS เท่านั้น ใช้เครื่องแยก Linux x86_64 ที่มี KVM, RAM อย่างน้อย 64 GB และพื้นที่ว่างอย่างน้อย 400 GB ทำตาม [คู่มือ Cuttlefish](docs/system.md) จาก checkout ที่เผยแพร่แล้ว เก็บ manifest และไฟล์ `.repo/wutos-build.sha256` คู่กับผล build

หลังบูต ใช้ `bash system/cuttlefish.sh verify-boot "$AOSP" "$SERIAL"` ก่อนเปลี่ยนบทบาทใด ๆ ตรวจ IME แยกด้วย `CHECK_INITIAL_IME=1` เมื่อปลดล็อกครั้งแรก รอ Browser ที่รองรับก่อนตรวจ `CHECK_INITIAL_BROWSER=1` แล้วจึงรัน smoke บนเครื่องเสมือนทิ้งได้ ทดสอบการเลือกของผู้ใช้หลังบูตซ้ำ ห้ามใช้ไฟล์นี้กับโทรศัพท์จริง
