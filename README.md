# älem: Карта және құрылғы мүмкіндіктері

**Жауапты:** Қанатұлы Ернұр, ИС-24А, Астана Халықаралық Университеті

Google картасы, еске салу хабарламасы, билет сканері, дауыспен іздеу.

Бұл älem қосымшасының бір модулі, жеке жиналмайды. Толық жоба: https://github.com/berikkqw/alem

**Стек:** Google Maps, WorkManager 2.10.0, ZXing 4.3.0, RecognizerIntent

| Файл | Не істейді |
|---|---|
| `ui/GoogleMapView.kt` | Google картасы: Maps SDK немесе WebView |
| `ui/MapScreen.kt` | Карта беті |
| `ui/DeviceInput.kt` | QR/штрихкод сканері және дауыс тану |
| `remind/Reminders.kt` | WorkManager: 24 сағат бұрын еске салу |
| `app/src/main/AndroidManifest.xml` | Рұқсаттар және Maps кілтінің орны |
