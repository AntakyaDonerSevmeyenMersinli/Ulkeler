# Ülkeler Modu (NeoForge 1.21.1)

TACZ silahlı askerleri olan, birbirleriyle diplomasi yapan, savaşan ve köy işgal eden ülkeler.

## Derleme
Bilgisayarda: `gradle build` (Java 21 gerekir) -> `build/libs/ulkeler-0.1.0.jar`
Telefondan / bilgisayarsız: projeyi bir GitHub deposuna yükle. `.github/workflows/build.yml`
otomatik derler; Actions sekmesinden "ulkeler-jar" dosyasını indir.

Oyunda mods klasörüne: bu jar + TACZ 1.2.0-hotfix (NeoForge 1.21.1) + bir silah paketi (gun pack).

## Komutlar
- `/ulkeler liste` – ülkeler ve başkent koordinatları
- `/ulkeler durum <ülke>` – ülke raporu ve diplomasi
- `/ulkeler haber` – dünya haberleri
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
Televizyon bloğu, askerlerin sıfırdan inşa yapması (şimdilik hazır başkent platformu), ekonomi/ticaret, ülkeye özel kıyafet.
