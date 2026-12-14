# ส่งต่องาน · 14 ธันวาคม 2026

## 0.2.0 บิลด์ 3 · รวมซอร์สทั้งสอง PR แล้ว ยังไม่เผยแพร่ Stable

[PR 11](https://github.com/thanawutmalirum29-creator/WutOS/pull/11) รวมที่ b7a3e0e แล้วจึงรวม [PR 12](https://github.com/thanawutmalirum29-creator/WutOS/pull/12) ที่ [987dfd6](https://github.com/thanawutmalirum29-creator/WutOS/commit/987dfd64041143289c46f552e299b4e6b62c6508) ตรวจแล้วว่าไฟล์ทั้งหมดตรงกับ a365d14 ที่ผ่าน CI ตรวจ [หลักฐานและลิงก์ CI](PROJECT_STATE.md) ที่รุ่นนี้ก่อนสั่งงานใหม่ การทดสอบ APK ใช้ข้อมูลจำลองบน Android 8 และ 15 รวมการติดตั้งทับและการยืนยันผ่าน Android ส่วนการสลับ Task ด้วย WutTasks กับ SystemUI และ OTA ต้องตรวจในอิมเมจที่บูตจริง

1. สาย APK ให้เจ้าของตรวจสำเนากุญแจและตั้งค่าเฉพาะบนเครื่องที่เชื่อถือได้ตามด้านล่าง ทดสอบ Home และ IME บนโทรศัพท์และแท็บเล็ตจริง การเข้าถึงด้วย TalkBack และการสลับเครือข่ายตาม [QA](docs/qa.md)
2. ก่อนส่งรุ่น ตรวจซอร์ส main, [เกณฑ์](ROADMAP.md) และ [ขั้นตอนเผยแพร่](BUILD.md) อีกครั้ง อย่าใช้ไฟล์จาก CI ของ PR มาแจก ใช้เฉพาะบิลด์ที่ผ่านงานลงนามและทดสอบของ Stable
3. สาย System ใช้เครื่องที่ผ่าน preflight ก่อนทำตามขั้นตอนท้ายเอกสาร ผลของ API 35 เป็นการทดสอบ APK แยกจาก Android 17 Cuttlefish

เริ่มจาก [AGENTS](AGENTS.md), [สถานะพร้อมหลักฐาน](PROJECT_STATE.md), [ปัญหา](KNOWN_ISSUES.md) และ [งานถัดไป](NEXT_TASKS.md) ตรวจสถานะทั้งสองคลังและผล CI ที่ SHA ปัจจุบันก่อนรันงานซ้ำ ดู [ประวัติการทดสอบก่อนรวม PR 4](https://github.com/thanawutmalirum29-creator/WutOS/blob/37fb55aeb3d1db2debd2bf63d8f7ed26b8da7d7c/HANDOFF.md) เมื่อต้องวิเคราะห์บั๊กเดิม

## ไฟล์เผยแพร่และการลงนาม

[0.1.1 Developer Preview 1](https://github.com/thanawutmalirum29-creator/WutOS/releases/tag/v0.1.1-dev.1) เผยแพร่จาก `37fb55a` แล้ว ตรวจไฟล์สาธารณะและ checksum ตรงกับ APK ที่ผ่าน CI รวมถึงตรวจภาพ 9 ภาพจากงานเดียวกัน ห้ามเผยแพร่ทับแท็กเดิม กุญแจทดสอบต่างจาก Alpha และรุ่นถาวร จึงติดตั้งทับกันไม่ได้ เปลี่ยน Home และแป้นพิมพ์กลับก่อนถอน WutOS ข้อมูลใน WutOS จะหาย ไม่ต้องถอน Wut Browser

**ยังยืนยันกุญแจถาวรไม่ได้** ตรวจชื่อไฟล์และประวัติ Git แล้ว ไม่พบกุญแจถาวรในพื้นที่งาน GitHub คืน Environments 0 รายการ แต่การอ่านชื่อ Secrets และ Variables ระดับคลังถูกปฏิเสธ (HTTP 403) ให้เจ้าของใช้ Linux ที่เข้ารหัสและเชื่อมต่อสื่อสำรองแยก รัน `python3 scripts/release-key.py setup /mnt/offline` โดยปรับจุดเมานต์ให้ถูกต้อง บนเครื่องที่ควบคุมได้ตาม [คู่มือภาษาไทย](docs/signing.md) จำกัด Environment `wutos-signing` ไว้ที่ main เท่านั้น ห้ามส่งกุญแจหรือรหัสผ่านในแชต ห้ามใช้กุญแจทดสอบแทน เมื่อพร้อมจริงให้ปฏิบัติตาม [BUILD](BUILD.md) การกรอก version ใน APK Edition บน main สร้าง signed-candidate โดยไม่สร้าง Release เว้นว่างสำหรับกุญแจทดสอบ หลังตรวจบนโทรศัพท์และแท็บเล็ตจริงครบทุกเกณฑ์แล้วเท่านั้น จึงใช้ Publish tested APK โดยระบุ run ID กับ SHA-256 ของ APK ที่ทดสอบ ค่านี้ตรวจได้เฉพาะไฟล์ ต้องตรวจผล QA ด้วย

## WutOS 0.2.0 บิลด์ 3 อยู่ระหว่างพัฒนา

ตรวจ [ผลล่าสุด](PROJECT_STATE.md) ก่อนเริ่มงานถัดไป ผล PR 8 บน API 35 ครอบคลุมภาษาไทยในโฟลเดอร์ใหญ่ การเริ่มวัดเฟรมใหม่ การรอข้อมูลรุ่นเมื่อโควตาหมด และการคืนค่า IME แล้ว ทดสอบเครื่องจำลองแบบซอฟต์แวร์แล้ว ยังเหลือเครื่องจริง แท็บเล็ต TalkBack และการสลับเครือข่ายจริง ดู [QA](docs/qa.md)

Wut Browser แยกคลัง รุ่นเสถียร v0.2.0 code 11 ยังไม่มีตัวรับลิงก์ทั่วไป [PR 25](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25) รวมเข้า main แล้ว รอไฟล์ทางการที่ใช้กุญแจเดิมและมีเลขบิลด์สูงกว่า 11 ก่อนทดสอบบทบาท default และลิงก์จากแอปอื่น การอัปเกรดจาก v0.1.9 รักษาภาษาอังกฤษ รหัสแอป และเวลาติดตั้งเดิมได้ ยังไม่ได้ยืนยันบุ๊กมาร์ก ประวัติ หรือเซสชัน Cloud ห้ามใช้บัญชีจริง

ตรวจแป้นผ่าน `python3 keyboard/generate.py --check --browser ../Wut-Browser` เมื่อต้นทางเปลี่ยน [CI](.github/workflows/browser.yml) อ่านไฟล์ที่สร้างจาก main ของ Browser มาตรวจเป็นข้อมูลเท่านั้น การติดตั้งและการนำเข้า AOSP ต้องใช้ stable APK ที่ผ่าน [ตัวตรวจ](scripts/browser-release.py) หากแก้ผังให้เพิ่มเลขรุ่น [มาตรฐานกลาง](keyboard/standard.json) และสร้าง bindings ทั้งสองคลังใหม่ตาม [คู่มือ](keyboard/README.md)

## System Edition

เครื่องพัฒนานี้ไม่ผ่าน preflight ด้านดิสก์ RAM และ KVM ตรวจพบเฉพาะผลบนโฮสต์และการซิงก์โครงการ WutOS เท่านั้น ใช้เครื่องแยก Linux x86_64 ที่มี KVM, RAM อย่างน้อย 64 GB และพื้นที่ว่างอย่างน้อย 400 GB ทำตาม [คู่มือ Cuttlefish](docs/system.md) จาก checkout ที่เผยแพร่แล้ว เก็บ manifest และไฟล์ `.repo/wutos-build.sha256` คู่กับผล build

หลังบูต ใช้ `bash system/cuttlefish.sh verify-boot "$AOSP" "$SERIAL"` ก่อนเปลี่ยนบทบาทใด ๆ ตรวจ IME แยกด้วย `CHECK_INITIAL_IME=1` เมื่อปลดล็อกครั้งแรก รอ Browser ที่รองรับก่อนตรวจ `CHECK_INITIAL_BROWSER=1` แล้วจึงรัน smoke บนเครื่องเสมือนทิ้งได้ ทดสอบการเลือกของผู้ใช้หลังบูตซ้ำ ห้ามใช้ไฟล์นี้กับโทรศัพท์จริง

หลังเริ่มใช้ Home บนเครื่องจำลองภาษาอังกฤษที่ปลดล็อก ให้รัน `bash system/cuttlefish.sh verify-recents "$AOSP" "$SERIAL"` เพื่อตรวจการสลับ Task และยกเลิกลบ Settings จากนั้นสคริปต์จะติดตั้ง WutProbe ตรวจสถานะในหน่วยความจำและยืนยันลบเฉพาะ Task ทดสอบก่อนถอนแอปทดสอบ ตรวจการหมุนจอและแยกโปรไฟล์ต่อ ตรวจแผง SystemUI และการตั้งค่าหลังรีบูตด้วยสคริปต์ smoke แยกกัน

ตรวจ `build-ota` และ `verify-ota` สำหรับ Virtual A/B เฉพาะ Cuttlefish เท่านั้น `ota-before` และ `ota-after` อ่านสถานะรอบการทดลอง update_engine ที่ผู้ทดสอบควบคุมเอง ใช้เขตเวลาเดิมทั้งสองครั้ง สร้างบันทึกใหม่เพื่อตรวจตัวตนการติดตั้ง Home และ Browser ทดสอบข้อมูลจำลองในแอปแยกต่างหาก ดู [ขั้นตอนและข้อจำกัด](docs/system.md) เก็บหลักฐานบูตสล็อตใหม่ สถานะ snapshot merge การกู้คืนและ rollback แยกจากผลทดสอบบนโฮสต์
