# ลำดับงานถัดไป

1. ตรวจ [Actions](https://github.com/thanawutmalirum29-creator/WutOS/actions) ของ SHA ล่าสุดและ [Releases](https://github.com/thanawutmalirum29-creator/WutOS/releases) โหลด APK และ checksum จาก release เดียวกัน เทียบกับไฟล์ที่ทดสอบ ยืนยัน package, certificate, versionCode และติดตั้งบน AVD ใหม่ ตรวจการตั้ง Home เริ่มต้นและการเปลี่ยนกลับ
2. ตรวจ [Wut Browser PR 25](https://github.com/thanawutmalirum29-creator/Wut-Browser/pull/25) และกระบวนการเผยแพร่เดิมก่อนรวมโค้ด ห้ามเปลี่ยน main ระหว่างที่ upstream ต้องเทียบ SHA เพื่อเผยแพร่ ตรวจการเปิดลิงก์จากแอปอื่นทั้งขณะเปิดและปิด Browser และให้ผู้ใช้เลือก default เอง ตรวจ APK ที่เผยแพร่จริงซ้ำ
3. ทดสอบ [ศูนย์อัปเดต](docs/update.md) บนเครือข่ายที่ Android ยืนยันแล้ว ตัดและต่อ Wi-Fi ทดสอบการปฏิเสธและยืนยันของ Android ตรวจข้อมูลตัวอย่างก่อนและหลังอัปเดต รวมถึงบุ๊กมาร์ก ประวัติ การตั้งค่าแป้น โปรไฟล์ Cloud และเซสชัน ห้ามใช้บัญชีจริง
4. ตรวจผัง [Wut Keyboard](keyboard/README.md) ทั้งสองคลัง ทดสอบ IME, Compose, Web, Cloud และ Desktop ด้วยภาษาไทย เครื่องหมายประกอบ การลบซ้ำ การยกเลิกและคัดลอกข้ามแอป เพิ่มการทดสอบอัตโนมัติสำหรับช่องรหัสผ่านและ PIN ในแอปอื่น
5. ทำ [ตารางทดสอบหน้าจอ](docs/qa.md) บนเครื่องจริงและแท็บเล็ต บันทึกการกด Power ถี่ สายเข้า นาฬิกาปลุก การยืนยันตัวตนไม่ผ่าน และการหยุดโปรเซส วัด [ประสิทธิภาพ](benchmarks/README.md) ซ้ำก่อนสรุปผล
6. ใช้เครื่อง Linux ที่ผ่าน preflight ซิงก์และสร้าง [System Edition](docs/system.md) ให้บูตบน Cuttlefish ตรวจ first unlock, บทบาท Home/IME/Browser, เปลี่ยนค่าแล้วรีบูต อ่านสถานะ SystemUI และกำลังไฟจริง ก่อนปรับ Keyguard, Doze, System Settings และออกแบบ OTA เฉพาะอุปกรณ์
