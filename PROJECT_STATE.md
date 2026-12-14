# สถานะโครงการ · 14 ธันวาคม 2026

**APK Edition** มี Wut Home และ Wut Keyboard ที่ติดตั้งกับ Android 8 ขึ้นไปได้ แพ็กเกจ `dev.wut.os` รุ่น 0.1.0 เลขบิลด์ 1 ช่องทดสอบ `v0.1.0-alpha.1` ใช้กุญแจเฉพาะบิลด์ ดูผลล่าสุดที่ [PR 1](https://github.com/thanawutmalirum29-creator/WutOS/pull/1), [APK CI](https://github.com/thanawutmalirum29-creator/WutOS/actions/workflows/apk.yml) และ [Releases](https://github.com/thanawutmalirum29-creator/WutOS/releases)

**System Edition** ใช้ AOSP `android-17.0.0_r2` และผลิตภัณฑ์ `wutos_cf_x86_64_phone` ยังไม่มีหลักฐานสร้างหรือบูตอิมเมจ ต้องใช้เครื่องเฉพาะตาม [คู่มือ](docs/system.md) เครื่องพัฒนารอบนี้มีพื้นที่รวม 32 GB, RAM 16 GiB และไม่มี KVM

## หลักฐานจากรอบพัฒนา

| ส่วน | ผลที่ตรวจพบ |
| --- | --- |
| SDK 36 / JDK 21 | สร้างและตรวจลายเซ็น APK v2/v3 สำเร็จ lint รอบหลังเพิ่ม monochrome มี 0 errors, 4 warnings ทดสอบโมเดล Home, Keyboard, Display, Tools, Cloud และ Update ผ่าน รวมกรณีขัดจังหวะการเปลี่ยนสถานะ 10,000 รอบและนโยบายอัปเดต 63 ข้อกับ 4 เส้นทางอัปเกรด |
| Android 8 API 26 x86 | ติดตั้ง เปิด Home ค้นหาและเปิด Settings ของ Android เปิดตัวอย่าง Lock, Sleep, Wake, AOD ออกและค้นหาหมวดตั้งค่าสำเร็จ ทดสอบซ้ำหลังเลื่อนการสร้าง widget host ไปเมื่อจำเป็น [ภาพจาก AVD](docs/screens/) และ [เวลาที่วัด](benchmarks/README.md) |
| Wut Keyboard 1.0.0 | ใช้ IME จาก APK พิมพ์ “Wut ไทย” ในแอป Android แยกต่างหาก ตรวจว่าปุ่มคลิปบอร์ดหายเมื่อเลือกช่อง Password และ PIN และ PIN เปิดหน้าตัวเลข คืนค่า IME ของเครื่องทดสอบแล้ว |
| Files และ Performance | ผ่าน Android instrumentation ด้วย DocumentsProvider และไฟล์จำลอง รวมการคัดลอก ย้าย ชื่อซ้ำ การตรวจปลายทางล้มเหลว การเก็บต้นฉบับและหน้าวัดค่า |
| Wut Browser | ตรวจ SHA-256 และผู้ลงนามของไฟล์เสถียร 0.1.8, 0.1.9 และ 0.2.0 ติดตั้งทับด้วย ADB บน AVD จาก code 9 เป็น 10 แล้วเป็น 11 และอ่าน firstInstallTime เดิม ศูนย์อัปเดตอ่านรุ่นที่ติดตั้งได้ ทดสอบบน Android แล้วว่าปฏิเสธไฟล์รุ่นเดิม ยอมรับไฟล์ 0.2.0 ที่ลงนามถูกต้อง และลบไฟล์แคชที่เปลี่ยนไปหนึ่งไบต์ ส่วนการตรวจผ่านเครือข่ายใน AVD ยังไม่สำเร็จ ดู [ข้อจำกัด](KNOWN_ISSUES.md) |
| Browser PR 25 | ที่ 23fafc8 ตรวจไฟล์ที่สร้างจากมาตรฐานแป้นร่วม ผ่าน Gradle unit tests, assembleDebug, lintDebug, web build, keyboard, tabs และ Cloud keyboard tests ในพื้นที่ทำงาน ทดสอบโค้ดแอปของ 8dff3b0 ร่วมกับ 0.2.0 อีกครั้งผ่าน unit tests, assembleDebug และ lintDebug ดูผลรวมกับ main จาก [CI ของต้นทาง](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25/checks) |
| System Edition | ตรวจ manifest, แพตช์บนซอร์สที่ตรึง, overlay, เฟรมบูต 14 ภาพ, ตัวสังเกตสถานะจำลอง 10,000 รอบ, เงื่อนไขเลือก IME ครั้งแรกและการป้องกันรัน smoke กับเครื่องผิดเป้าหมาย |

เครื่อง API 26 มี WebView APK แต่ไม่มี provider ที่ Android เปิดใช้ได้ จึงพบการปิดตัวของ Browser 0.1.9 แก้ให้ไอคอน Wut Home ตรวจใบรับรองและ provider ก่อนเปิด และตรวจแล้วว่าแสดงทางไปตั้งค่า Android เมื่อใช้งานไม่ได้ รุ่น 0.2.0 ที่เผยแพร่ยังไม่รวม PR 25

[การตรวจ Browser บน Android 15](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49225761211) ที่ f5fddb0 ตรวจและเปิด APK ทางการ 0.2.0 จาก Wut Home ได้จริง แล้วกลับหน้าหลัก ไม่มี crash หรือ ANR ภาพแสดงหน้าเว็บกำลังตรวจการเชื่อมต่อ หลักฐานนี้ครอบคลุมการเริ่มแอปเท่านั้น

[การทดสอบ APK ก่อนหน้า](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49225143085) ผ่านบน API 35 รอบ f5fddb0 หมดเวลาที่การเปิด Home ครั้งแรก จึงย้ายการรอลงทะเบียน IME ไปก่อนเปิด Home ใช้ am start -W และให้ทดสอบซ้ำได้ครั้งเดียวเฉพาะเมื่อ launcher เดิมกลับมาอยู่ด้านหน้า พร้อมเก็บภาพเมื่อรอเกินเวลา ตรวจผลล่าสุดของ SHA บน PR และ main อีกครั้ง การผ่านบน AVD ยังไม่ยืนยันฮาร์ดแวร์จริง การตรวจข้อมูลส่วนตัวระหว่างอัปเดต หรือ OTA
