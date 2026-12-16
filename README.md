# ELTAR Mail — Android aplikace (zdrojový projekt)

**Verze 1.2.4, minimum Android 8.0 (API 26).**

ELTAR Mail slouží pouze ke sledování doručených zpráv ve více schránkách. Na hlavní obrazovce je u každé schránky počet e-mailů doručených dnes od místní půlnoci. Nově zachycené e-maily se hlásí systémovou notifikací.

## Co funguje

- Více účtů na Seznamu, Centru a vlastních doménách (včetně WEDOS).
- Přihlášení do schránek pouze přes šifrovaný IMAP/TLS port **993** s kontrolou certifikátu a názvu serveru.
- Pouze příkazy `EXAMINE`, `UID SEARCH` a `UID FETCH (UID INTERNALDATE)`; e-mailové zprávy, předměty, odesílatelé ani přílohy se nestahují.
- Dnešní počet zpráv podle času přijetí na server (`INTERNALDATE`); přečtení na jiném zařízení nic nemění.
- Na první kontrole se určí výchozí UID, ale neposílají se oznámení o starých zprávách.
- Při další kontrole se hlásí jen nové UID. UIDVALIDITY brání falešným upozorněním po obnovení schránky.
- Ruční kontrola velkým tlačítkem.
- Automatická kontrola pomocí **Android JobScheduler** přibližně každých 30 minut; naplánovaná úloha přežije restart telefonu.
- Zobrazení chyby při neúspěšné kontrole a oznámení po třech po sobě jdoucích chybách.
- Přidávání, úprava, pozastavení a smazání schránek.
- Vlastní obrázek/ikona schránky; ořízne se na čtverec, zmenší na 192 × 192 px, uloží jako úsporný WebP a zůstane uvnitř aplikace.
- HTTPS adresa webmailu. Klepnutí na kartu schránky nebo její oznámení otevře webmail ve výchozím prohlížeči telefonu.
- Hesla uložená šifrovaně pomocí **AES-GCM + Android Keystore**. Nezálohuje se ani heslo, ani šifrovací klíč. Žádná telemetrie nebo prostřední server ELTARu.
- Aplikace komunikuje pouze přímo s nastavenými IMAP servery. Servery ELTARu se nepoužívají.

## APK a sestavení

**[Stáhnout ELTAR Mail 1.2.4 APK](https://github.com/jakubschlieder-commits/eltar/raw/main/downloads/ELTAR-Mail-1.2.4.apk)**

Verze 1.2.4 obsahuje novou ikonu ELTAR s obálkou a spolehlivější aktualizaci stavu připojení na otevřené obrazovce. Nainstaluj ji přímo přes 1.2.1 až 1.2.3, které mají stejný podpis i identifikátor `cz.eltar.mail.app`. Při první instalaci povol oznámení. Pokud ještě používáš vývojovou verzi 1.2.0, nová aplikace se nainstaluje vedle ní a schránky je třeba zadat znovu.

Zelené **OK** znamená, že je dostupný internet a žádná zapnutá schránka nehlásí chybu. Červená **CHYBA** označuje výpadek připojení nebo neúspěšnou kontrolu zapnuté schránky. Pod tlačítkem je čas posledního pokusu o kontrolu včetně neúspěšného. Bez první kontroly se místo času zobrazí „Zatím bez kontroly“.

GitHub Actions sestaví nepodepsanou verzi pro místní podpis. Soukromý klíč do repozitáře nepatří.

Projekt lze sestavit také ručně v Android Studiu:

1. Nainstaluj **Android Studio** a v SDK Manageru přidej **Android SDK Platform 35** (Android 15), Android SDK Build-Tools a JDK 17 nebo novější (Android Studio jej obvykle má).
2. Rozbal složku `ELTAR-Mail` a ve Studiu ji otevři přes **Open**. Povol Gradle Sync.
3. V menu použij **Build → Build Bundle(s) / APK(s) → Build APK(s)**, případně v terminálu projektu spusť `gradlew.bat assembleDebug`.
4. APK bude po úspěšném sestavení v `app/build/outputs/apk/debug/app-debug.apk`.
5. Přenes APK do telefonu, povol instalaci aplikací z daného zdroje, nainstaluj. Aplikaci při prvním spuštění povol notifikace.

Projekt používá Android Gradle Plugin 8.13.2 a Gradle 8.13. V projektu je drobný lokálně kompilovaný bootstrap (`gradle/wrapper/gradle-wrapper.jar`), jehož **zdrojový kód** je v `bootstrap-src/`; při prvním použití stáhne Gradle 8.13 z `https://services.gradle.org/`. Není to originální Gradle Wrapper JAR. Lze jej nahradit oficiálním pomocí `gradle wrapper --gradle-version 8.13`.

## Používání

1. Klepni na ozubené kolečko vpravo nahoře a vyber **Přidat schránku**. Vyplň název, e-mail a přihlašovací údaje.
2. Zadej adresu IMAP serveru podle pokynů poskytovatele e-mailu. Zadej **heslo pro aplikaci**, pokud jej poskytovatel vyžaduje, a povol přístup přes IMAP.
3. Přidej zabezpečenou adresu webmailu a volitelně vlastní ikonu. Stiskni **Přidat a začít hlídat**.
4. Proběhne první kontrola a zobrazí se dnešní počet. Další nové e-maily se oznámí systémovou notifikací.
5. Klepnutí na kartu schránky otevře její webmail ve výchozím prohlížeči. Tři tečky napravo otevřou úpravu, pozastavení nebo smazání schránky.
6. Kdykoliv lze klepnout na **Zkontrolovat teď**; jinak kontrolu spouští Android přibližně každých 30 minut.

### Důležitá omezení

- **Přesných 30 minut není garantovaných.** Android může pravidelnou úlohu kvůli úspoře baterie, režimu Doze nebo nedostupnému internetu odložit. Tlačítko ruční kontroly je vždy dostupné.
- Sleduje se pouze složka **INBOX**. Spam a další složky se nepočítají.
- E-maily smazané mezi dvěma kontrolami nemusí být zachyceny.
- Některé poskytovatelské schránky mohou vyžadovat jiné ověřování než heslo IMAP. Tato verze podporuje IMAP `LOGIN`, nikoli OAuth.
- Při odinstalaci se odstraní lokálně uložené účty a nastavení; e-maily na serveru zůstanou beze změny.
- Při odinstalaci se odstraní také zmenšené vlastní ikony. Původní obrázky v galerii telefonu aplikace nemění.
- Zdrojový kód používá vlastní read-only IMAP klient a nepřidává knihovnu, která by stahovala předměty, odesílatele nebo těla zpráv.

## Zdroje

`app/src/main/java/cz/eltar/mail/` — zdrojový kód aplikace, obrazovky, úložiště, síťová kontrola, notifikace, plánování.

`app/src/main/AndroidManifest.xml` — deklarace oprávnění a služeb.

`app/src/main/res/` — vizuální styl a ikona.

`bootstrap-src/` — čitelný zdrojový kód doplňkového Gradle bootstrapu.

## Bezpečnost

**Nikomu neposílej hesla ke schránkám** při sestavování. Přístupové údaje se zadávají až v aplikaci na tvém vlastním telefonu. Projekt neobsahuje skutečné e-mailové adresy, hesla ani serverové tokeny.
