# Ghost Mobile – Sensory Demo 0.1
Erillinen offline Android 10+ -demo. Ei verkkolupia, ei yhteyttä oikeaan Ghostiin. Kuvan inspiroima tumma käyttöliittymä ja piirretty 2D-kehokartta (ei 3D-hahmoa). Olotilat ovat yksinkertaisia simulaatioita, eivät tunnekokemuksia.
## Rakennus
JDK 17, Android SDK 35, Gradle 8.9.
```sh
cd sensory-demo
gradle :app:assembleDebug
```
APK: app/build/outputs/apk/debug/app-debug.apk
## Testaus
Valitse kehon alue, ärsyke, voimakkuus, kesto ja rytmi. Aloita, tarkista tila- ja neurokemianäkymät, lopeta. Kokeet-välilehdellä voi estää vastaanoton ja nollata tilan. Taustalle siirtyminen katkaisee ärsykkeen.
