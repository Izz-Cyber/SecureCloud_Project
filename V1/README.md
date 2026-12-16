# SecureCloud – منصة استضافة سحابية آمنة (مشروع CloudSim 3.0.3)

مشروع محاكاة متكامل لبيئة شركة افتراضية متخصصة في الاستضافة السحابية الآمنة (**SecureCloud**) باستخدام أداة **CloudSim 3.0.3** ومكتباتها المحلية المضمّنة داخل مجلد `jars/` بحيث يعمل المشروع مباشرة بعد فك ضغطه على Windows دون أي مسارات خارجية.

---

## الهيكل التنظيمي للفرق الأربعة ومسؤولياتها

| # | الفريق | المسؤوليات التشغيلية | الارتباط بمكونات المحاكاة في CloudSim |
| :-: | :--- | :--- | :--- |
| 1 | **فريق البنية التحتية والشبكات** | تصميم وإدارة عقد الشبكة والوصلات وتحديد عرض النطاق وزمن التأخير. | ملف `securecloud_topology.brite` (7 عقد، 6 وصلات 1..6)، و`TopologySetup.java`، و`ServiceAwareBroker.java`. |
| 2 | **فريق الأمن السيبراني والمراقبة** | الإشراف على جدار الحماية السحابي وأنظمة كشف التسلل وحماية الويب (`WAF/IDS`). | أحمال الفحص الأمني (10 Cloudlets) الموجهة إلى `Node 5` وتُنفّذ على فئة `Secure-Pro`. |
| 3 | **فريق العمليات السحابية والاستضافة** | تشغيل مركز البيانات والخوادم المضيفة والآلات الافتراضية وسياسات الجدولة والتخصيص. | `SecureCloud_DC`، الـ 4 `Hosts`، الـ 10 `VMs` (3 فئات)، وسياسات `FirstFit / BestFit / WorstFit` و`TimeShared / SpaceShared`. |
| 4 | **فريق الدعم الفني وإدارة العملاء** | استقبال طلبات العملاء ومتابعة تنفيذها وتوثيق مؤشرات الأداء والتكاليف. | إرسال الـ 50 `Cloudlets` عبر `ServiceAwareBroker` وتصدير تقارير `CSV` والوثيقة الرسمية `PDF`. |

---

## هيكل المشروع

```text
SecureCloud_Project/
├── jars/                                 # مكتبات CloudSim 3.0.3 و Commons-Math المحلية (مستقل ذاتياً)
├── src/securecloud/
│   ├── SecureCloudSimulation.java        # نقطة التشغيل الرئيسية (6 سيناريوهات + اختبار تمييز السياسات)
│   ├── config/SecureCloudConfig.java     # مواصفات المركز والخوادم والآلات الافتراضية والتسعير الافتراضي
│   ├── network/
│   │   ├── TopologySetup.java            # إعداد طوبولوجيا BRITE والتحقق من مسارات الخدمات الأربع
│   │   └── ServiceAwareBroker.java       # وسيط يطبّق زمن التأخير الفعلي لكل خدمة وفق مسارها في BRITE
│   ├── policies/
│   │   ├── VmAllocationPolicyFirstFit.java
│   │   ├── VmAllocationPolicyBestFit.java
│   │   └── VmAllocationPolicyWorstFit.java
│   ├── cost/CostCalculator.java          # معادلات التكلفة الأربع بتوزيع متناسب مع زمن التنفيذ
│   └── reporting/
│       ├── SimulationMetrics.java        # قياس Execution Time, Waiting Time, Makespan, CPU Utilization
│       └── CsvExporter.java              # تصدير ملفات CSV تلقائياً
├── resources/
│   └── securecloud_topology.brite        # طوبولوجيا الشبكة (7 Nodes, 6 Edges مرقمة 1..6)
├── output/
│   ├── securecloud_results.csv           # المخرج الإلزامي (50 Cloudlet بالأعمدة الثمانية المطلوبة)
│   ├── scenario_comparison.csv           # مقارنة السيناريوهات الستة
│   ├── vm_config_cost_analysis.csv       # تحليل تكلفة فئات الآلات الافتراضية الثلاث
│   └── console_output.txt                # سجل تشغيل المحاكاة الكامل
├── diagrams/
│   ├── SecureCloud_Network_Topology.drawio
│   └── SecureCloud_Architecture.drawio
├── SecureCloud_Report.pdf                # الوثيقة الرسمية الكاملة (8 أقسام + معادلات + رسوم بيانية)
├── run.bat                               # تشغيل مباشر على Windows (CMD) باستخدام jars/ المحلية
└── run.ps1                               # تشغيل مباشر على PowerShell باستخدام jars/ المحلية
```

---

## طريقة التشغيل (Windows)

لا يتطلب المشروع أي تعديل يدوي للمسارات (المتطلب الوحيد هو وجود `JDK` في `PATH`):

- **عبر Windows CMD:** شغل `run.bat`
- **عبر PowerShell:** شغل `.\run.ps1`

يقوم السكربت تلقائياً بالتحقق من وجود مكتبات `jars\` وملف `securecloud_topology.brite`، ثم ترجمة جميع ملفات Java وتشغيل السيناريوهات الستة + اختبار تمييز سياسات تخصيص الـ VMs + تصدير ملفات `CSV` المحدّثة، ويرجع رمز خروج (`Exit Code`) غير صفري في حال حدوث أي خطأ.
