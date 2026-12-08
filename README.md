# Ülkeler Modu (NeoForge 1.21.1)

TACZ silahlı askerleri olan, birbirleriyle diplomasi yapan, savaşan ve köy işgal eden ülkeler.

## Derleme
Bilgisayarda: `gradle build` (Java 21 gerekir) -> `build/libs/ulkeler-0.1.0.jar`
Telefondan / bilgisayarsız: projeyi bir GitHub deposuna yükle. `.github/workflows/build.yml`
otomatik derler; Actions sekmesinden "ulkeler-jar" dosyasını indir.

Oyunda mods klasörüne: bu jar + TACZ 1.2.0-hotfix (NeoForge 1.21.1) + bir silah paketi (gun pack).

## Yenilikler (0.5)
- **Askerler zayıfladı**: asker hasarı ×0.45 (boss'lara ek ×0.2, Wither artık tek atışta ölmez), can ×0.65, daha geniş sapma, atışlar arası bekleme ve kısa seriler. Hepsi config'de: `askerHasarCarpani`, `bossHasarCarpani`, `askerCanCarpani`, `atesAraligi`.
- **Dünya Savaşı**: dünya iki bloğa bölünür, savaşlar uzar. Savaş sürerken hava ara ara fırtınalı olur, cephe bölgesinde top mermileri düşer (blok hasarı yok, can yakar), cephe mangaları yakınında savaşır, savaştaki ülkelerin askerleri oyunculara saldırır. Sohbette "Savaş Radyosu" propaganda, resmî ve gerçek kayıp rakamlarını yayınlar. Ayarlar: `[dunyaSavasi]` bölümü.
- **Savaş ekonomisi ve güç zehirlenmesi**: savaşı kazanan ülkenin refahı fırlar (halk savaş destekçisi olur), ama zafer arttıkça "güç sarhoşluğu" birikir; köy yıkımı, soykırım ve saldırgan savaşlar "vahşet sicili"ni yükseltir. Sonunda refah, istikrar ve ordu gecikmeli ama sert çöker, vahşet ne kadar çoksa düşüş o kadar ağır.
- **Komutlar bloklara taşındı**: Kayıt Bürosu (katıl/ayrıl/örgüt), Görev Panosu (görev al/teslim/iptal), Seçim Sandığı (oy ver/aday ol). Başkentte saray önünde hazır durur, yaratıcı sekmesinde de var. `/ulkeler` artık sadece bilgi ve yönetici komutları: `liste, durum, haber, konum` ve op için `gazete, adim, asker, git`.

## Yenilikler (0.4)
- **Düzeltmeler**: lider saldırısında nüfus patlaması (takviye artık bekleme süreli: `takviyeSaniye`), çok daha fazla isim/soyisim (~200x200, tekrar azaltıldı), nüfus verileri, 94. günden sonra durma (simülasyon baştan yazıldı: sürekli olay, savaş, kriz), TV dokusu ve tam blok, duvar içinde doğma (güvenli konum araması), başkent arazi düzenleme (tepe birleşmesi, yüksek kapı, yarım ağaç yok), kulelerde uçan bayrak/fener, TV yazı taşması, Kara Kartal renkleri.
- **Yeni ülkeler**: Mavi Taht Krallığı, Zümrüt Krallık, Bakır Hanedanlığı (toplam 9).
- **Karakollar**: sınır ve köy karakolları gerçekten kurulur ve nöbet tutulur.
- **Refah**: her ülkenin refahı var; düşük refah örgüt doğurur (diktatörlüklerde daha çok). Darbe ancak örgüt başkenti kuşatıp ele geçirirse olur.
- **Oyuncu sistemi**: ülkeye/örgüte katıl, görev al, rütbe ve ödül kazan, kahraman ol. Cumhuriyetlerde gerçek seçim: oy ver, aday ol.
- **Kara liste, kahramanlar, dünya savaşı, sıralamalar** (en güçlü ordu, ekonomi, istikrar, refah, nüfus, köy), gazetede "Yönetim" ve "Sıralama" sekmeleri, daha iyi harita.
- Başkentlerde sivil köylüler, pazar tezgâhları, kuyu, eğitim alanı ve daha fazla yapı.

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
- `/ulkeler liste`, `durum <ülke>`, `haber`, `konum` – bilgi
- Yetkili (op): `gazete <ülke>`, `adim`, `asker <ülke>`, `git <ülke>`
- Oyuncu işlemleri artık bloklarla: Kayıt Bürosu, Görev Panosu, Seçim Sandığı, Televizyon, Gazete.

## Ayarlar (config/ulkeler-common.toml)
- `adimTicks`: simülasyon hızı (12000 tick = 10 dk = 1 "gün")
- `takviyeSaniye`: ölen askerin yerine yenisi gelme süresi
- `siviller`: başkentte köylü doğsun mu
- `oyuncuyaSaldir`: kapalı = askerler oyuncuya dokunmaz
- `seviye0..4`: rütbe seviyesine göre TACZ silah id'leri. **Yüklü gun pack'te olan id'lerle değiştir.**

## Nasıl işler
Dünya modeli (`model` paketi) oyuncudan bağımsız çalışır: iliskiler ideolojiye göre kayar, ittifaklar kurulur/bozulur,
düşman ülkeler rakibin içinde isyan örgütü destekler, savaşlar çıkar, müttefikler katılır, köyler işgal edilir,
istikrar düşünce darbe olur. Sonuçları model belirler; oyun dünyasındaki askerler bunu görselleştirir.

## Bilinen eksikler (sonraki sürüm)
Askerlerin sıfırdan inşa yapması, ekonomi/ticaret, desenli bayraklar.

## Not
Başkent yeri dünya oluşurken seçilir. Eski dünyada zaten inşa edilmiş başkentler yerinde kalır; temiz sonuç için yeni dünya aç.
