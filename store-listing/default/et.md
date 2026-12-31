# Estonian (Estonia) — `et`

## Title
Ekraani info (ResCheck)

## Short description
Ekraani info, DPI, Hz, HDR, Camera2 ja testid – telefon, TV, XR ja Wear OS.

## Full description
ResCheck – Põhjalik ekraani, meedia, kaamera ja riistvara diagnostika

Kas soovid kiiresti kontrollida oma seadme täpset ekraani resolutsiooni, DPI-klassi, värskendussagedust, videokoodekeid, Camera2 andmeid või riistvara näitajaid? Olenemata sellest, kas oled arendaja, kes testib kohanduvaid paigutusi, disainer, kes kontrollib pikslitihedust, või tehnikahuviline uue telefoni, tahvli, volditava seadme, Chromebooki, Android TV, Android XR peakomplekti või Wear OS kellaga – ResCheck koondab kõik olulised näitajad ja ekraanitestid ühte kiiresse rakendusse.

Puuduta mis tahes näitajat, et lugeda arusaadavat selgitust, vaadata täpset Androidi API või ressursikausta viidet (nt res/drawable-xxhdpi/ või values-sw600dp/) ning kasutada reaalajas tööriistu.

Ekraani paneel, paigutus ja sisseehitatud testid
• Füüsiline, kasutatav ja loogiline resolutsioon: Täpsed pikslimõõdud (px), suurus dp-des, vähim laius (swdp), ekraani diagonaal ning selgitus füüsilise, kasutatava ja TV kasutajaliidese resolutsiooni erinevuse kohta koos otseteega ekraaniseadetesse.
• Tihedus, DP ↔ PX kalkulaator ja kvalifikaatorid: Loogiline ja füüsiline DPI, tihedusgrupp (mdpi kuni xxxhdpi), fondi skaala eelvaade, interaktiivne DP ↔ PX / SP teisendaja ja ühe puudutusega ressursikvalifikaatorite kopeerimine (nt sw411dp-xxhdpi).
• Värskendussagedus, HDR ja ekraanitestid: Aktiivne Hz, toetatud kuvarežiimid, HDR-vormingud (Dolby Vision, HDR10, HDR10+, HLG), lai värvigamma ja mitme ekraani tugi – lisaks sälgu ja ruudustiku inspektor, surnud pikslite / OLED ühtluse test ning reaalajas Hz (VRR) tester.
• Akna ja volditava seadme monitor: Jälgi reaalajas aknaklassi (Compact kuni Extra-Large) ja volditava seadme asendit (Flat, Book, Tabletop).

Videokoodekid, Camera2 ja riistvara diagnostika
• Video taasesitus ja Widevine DRM: Riistvaralised ja tarkvaralised dekoodrid (H.264, H.265/HEVC, VP9, AV1, Dolby Vision), max resolutsioon ja FPS, 10-bitise HDR-video tugi, soovituslik kodeerimissäte, Widevine L1/L3 ja HDCP tase.
• Camera2 võimekus (ilma loata): Kaamera suund, megapikslid, sensori suurus, avad (f/), 35 mm ekvivalentne fookuskaugus, max foto-/video- ja aegluubi režiimid, suum, riistvaratase (LEGACY kuni LEVEL_3), RAW/OIS/EIS/10-bitine HDR, mitmikläätsed ja Camera2 laiendused – kaameraluba küsimata.
• Esiletõstud, mälu, GPU, WebView ja andurid: Seadme esiletõstud, süsteemi RAM, rakenduse mälu piirangud, 4 KB / 16 KB mälulehe suurus, SoC ja CPU tuumad, salvestusruum, GPU renderdaja ja max tekstuuri suurus, Vulkan ja OpenGL ES, Android System WebView versioon, CPU ABI-d ning riistvaraandurid.

Loodud igale Androidi ekraanile
• Telefonid, volditavad seadmed ja tahvlid: Material 3 hele, tume ja Dynamic Color teema, muudetava suurusega kõrvuti paneelid ja Tabletop-tugi.
• Töölaud ja Chromebookid: Mitu akent ja instantsi, ruudustiku-/loendivaade, mitmikvalik, lohistamine ja klaviatuuri kiirklahvid (Ctrl+F, Ctrl+C, Ctrl+P, Ctrl+N).
• Android TV: Kahe paneeliga puldisõbralik liides reaalajas selgituste ja telerile kohandatud ekraanitestidega.
• Android XR: Home Space ühe puudutusega Full Space lülitiga, kumerad teisaldatavad ruumipaneelid, hõljuvad orbiterid ja reaalajas XR-andmed.
• Wear OS: Iseseisev Material 3 kellarakendus ümaratele ja kandilistele (sh 225 dp) ekraanidele koos krooniratta, kellaandurite, OLED/VRR testide ja ühe puudutusega raporti saatmisega telefoni.

Eksport, printimine ja privaatsus
• Kopeeri, jaga ja ekspordi: Kopeeri üksikuid väärtusi või täisraport, ekspordi .txt-, .md-, .json-vormingus või privaatsussõbraliku diagnostikaraportina (.md) või salvesta PDF-ina.
• Null luba ja 100% avatud lähtekood: Täielikult võrguühenduseta, ilma reklaamide, jälgijate ja lubadeta.

Vaata lähtekoodi aadressil https://github.com/harri35/res-check
