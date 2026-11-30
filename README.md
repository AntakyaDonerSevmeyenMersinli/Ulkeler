# Ülkeler Modu (NeoForge 1.21.1)

TACZ silahlı askerleri olan, birbirleriyle diplomasi yapan, savaşan ve köy işgal eden ülkeler.

## Derleme
Bilgisayarda: `gradle build` (Java 21 gerekir) -> `build/libs/ulkeler-0.1.0.jar`
Telefondan / bilgisayarsız: projeyi bir GitHub deposuna yükle. `.github/workflows/build.yml`
otomatik derler; Actions sekmesinden "ulkeler-jar" dosyasını indir.

Oyunda mods klasörüne: bu jar + TACZ 1.2.0-hotfix (NeoForge 1.21.1) + bir silah paketi (gun pack).

## Yenilikler (0.3)
- **Gazete arayüzü**: Gazeteye sağ tık → kâğıt görünümlü ekran (Genel, Diplomasi, Haberler, Harita, Dünya sekmeleri; < > ile ülke değiştir).
- **Televizyon bloğu**: Yaratıcı sekmesinde "Televizyon". Sağ tık → yakındaki ülkenin canlı haber kanalı.
- **Büyük başkent** (29x29 kale): duvarlar ve kuleler, saray + taht salonu, kışla, basın merkezi (TV'ler + bedava gazete sandığı), cephanelik, hastane, bahçeler, lambalar, kum torbası siperleri. Eski başkentler oyuncu yaklaşınca yeni yapıyla yeniden kurulur.
- **Lider**: tahtında durur; vurulunca anında karşılık verir, "Muhafızlar!" diye bağırır, yardım çağırır. Öldürülünce makam birkaç gün BOŞ kalır (config: liderGecisAdim), sonra yeni lider belirlenir; ülke istikrarı düşer.
- **Nüfus sistemi**: Her ülkenin nüfusu ve yedek askeri var. Her yeni asker yedekten harcanır; yedek nüfustan yavaş yavaş dolar (config: askerYetistirmeHizi). Asker öldürmek nüfusu düşürür.
- **Asker YZ**: ilerle / ateş / yana kay / siper / geri çekil, takım uyarısı, kuşatma, hedef değiştirme.

## Yenilikler (0.2)
- Başkentler artık düz karaya kuruluyor (okyanus/dağ duvarı yok), ülkenin renginde bayrak ve kenarlık
- Her ülkenin lideri başkentte, bayrak direğinin yanında durur (öldürülürse ülke karışır, yeni lider gelir)
- Askerler nişanı doğru alıyor; ilerler, yana kayar, siper alır, hedefi yandan kuşatır, takım arkadaşını uyarır
- Örgütlerin gerçek kampı ve üyeleri var (siyah bayraklı kamp); gazetede konumu yazar
- Ülkeye göre farklı üniformalar, lider ve örgüt kıyafetleri
- Yaratıcı envanterde "Ülkeler" sekmesi: asker yumurtası, her ülkenin gazetesi ve bayrağı
- Gazete ve komutlar konumları JourneyMap yol noktası olarak yazar (tıkla, haritana eklensin)

## Komutlar
- `/ulkeler liste` – ülkeler ve başkent koordinatları
- `/ulkeler durum <ülke>` – ülke raporu ve diplomasi
- `/ulkeler haber` – dünya haberleri
- `/ulkeler konum` – tüm başkent, köy ve örgüt üslerinin konumu (JourneyMap'e tıkla-ekle)
- `/ulkeler gazete <ülke>` – o ülkenin gazetesini ver (sağ tık = oku). Etiketsiz gazete en yakın başkentinkini gösterir.
- Yetkili (op): `/ulkeler adim` (simülasyonu bir gün ilerlet), `/ulkeler asker <ülke>`, `/ulkeler git <ülke>`

## Ayarlar (config/ulkeler-common.toml)
- `adimTicks`: simülasyon hızı (12000 tick = 10 dk = 1 "gün")
- `oyuncuyaSaldir`: kapalı = askerler oyuncuya dokunmaz
- `seviye0..4`: rütbe seviyesine göre TACZ silah id'leri. **Yüklü gun pack'te olan id'lerle değiştir.**

## Nasıl işler
Dünya modeli (`model` paketi) oyuncudan bağımsız çalışır: iliskiler ideolojiye göre kayar, ittifaklar kurulur/bozulur,
düşman ülkeler rakibin içinde isyan örgütü destekler, savaşlar çıkar, müttefikler katılır, köyler işgal edilir,
istikrar düşünce darbe olur. Sonuçları model belirler; oyun dünyasındaki askerler bunu görselleştirir.

## Bilinen eksikler (sonraki sürüm)
Televizyon bloğu, askerlerin sıfırdan inşa yapması (şimdilik hazır başkent platformu), ekonomi/ticaret, desenli bayraklar.

## Not
Başkent yeri dünya oluşurken seçilir. Eski dünyada zaten inşa edilmiş başkentler yerinde kalır; temiz sonuç için yeni dünya aç.
