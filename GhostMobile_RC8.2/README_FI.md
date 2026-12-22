# Ghost Mobile RC8.2 – käyttöliittymä- ja yhteysperusta

Tämä kehitysversio perustuu RC8.1:n lähdekoodiin. Tailscale, HTTPS ja /observe-protokolla pysyvät samoina. Nykyinen RC7 Gateway toimii ilman päivitystä. L1, muisti ja identiteetti eivät muutu.

## Uutta
- Pysty- ja vaakasuuntainen käyttöliittymä: kameran näkymä ja ohjaimet ovat vaaka-asennossa rinnakkain.
- Kameran esikatselu sovitetaan mitatun kuvaformaatin ja kameran/näytön asennon perusteella ilman venytystä; tarvittaessa mustat reunat.
- Androidin asennonmuutos käsitellään samassa Activityssa. Aistit pysähtyvät edelleen taustalle siirryttäessä.
- Yhteysasetukset tallennetaan ensimmäisen Tallenna ja yhdistä -painalluksen jälkeen. Avain salataan Android Keystoren AES-GCM-avaimella. Avainta ei ole lähdekoodissa.
- Automaattinen ping viiden sekunnin välein sovelluksen ollessa näkyvissä; katkennut yhteys testataan uudelleen. Kamera/mikrofoni eivät käynnisty automaattisesti.
- Companion / Resource -profiilin paikallinen valinta (esikatselu, ei vielä palvelimen käyttöoikeuksia).

## Kääntäminen Bazzitessa
Pura ZIP kotihakemistoon. Avaa terminaali:

```bash
distrobox enter ghost-mobile-dev
cd ~/GhostMobile_RC8.2
bash rakenna.sh
```

APK: ~/Lataukset/GhostMobile_RC8.2.apk. Jos Gradlen tai SDK:n sijainti poikkeaa aiemmasta, aseta ANDROID_HOME ja PATH. GitHub Actions -malli sisältyy pakettiin; sitä ei ole tässä versiossa lähetetty GitHubiin eikä APK:ta ole vielä käännetty.

Asennus: sama pakettitunnus fi.ghost.mobile. Jos Android ilmoittaa allekirjoitusristiriidasta, käytä samaa allekirjoitusavainta kuin aikaisemmin tai poista vanha sovellus (paikalliset asetukset menetetään). Tietokoneen Ghost-muisti säilyy.

## Yhdistäminen
Tailscale aktiivinen. Anna tuttu HTTPS-osoite, valinnainen Tailscale IPv4 ja nykyinen Gatewayn avain paikallisesti. Valitse Companion ja paina Tallenna ja yhdistä. Älä julkaise avainta. Avaa yhteysasetukset tarvittaessa uudelleen.

## L5
Nykyistä Gatewayta ei tarvitse vaihtaa tätä käyttöliittymäpäivitystä varten. Paketti sisältää alkuperäiset RC8.1:n L5-tiedostot ja testit sekä valinnaisen asenna_l5.sh -asennusskriptin. Älä aja samanaikaisesti kahta runtimea samaan tietokantaan. Asennus varmuuskopioi korvattavat tiedostot eikä koske tietokantaan. Käynnistä tarvittaessa nykyisellä komennolla ja samalla output-hakemistolla.

## Testaus ja rajaukset
Gatewayn 7 yksikkötestiä läpäisty. Android-käännös ja fyysinen kameran kääntötesti ovat tekemättä. Testaa pysty/vaaka, etu/takakamera, taustalle siirtyminen, 4G-katkos ja asetusten säilyminen. Tämä versio lähettää yhä vain valo-, liike- ja äänipiirteitä, ei raakavideota tai ääntä. QR-paritus, palvelimen vahvistamat laiteprofiilit, etätallennus, laskenta ja kaksisuuntainen puhe eivät vielä sisälly toteutukseen. Tailscale-sovellus tarvitaan edelleen.
