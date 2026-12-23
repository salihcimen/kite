<p align="center">
  <img src="docs/images/icon.png" width="88" alt="">
</p>

<h1 align="center">Kite</h1>

<p align="center">
  League of Legends istemcisini telefondan yönet.<br>
  Maçı kabul et, yasakla, seç, rünlerini ayarla; telefon yanında değilken bilgisayar senin yerine yapsın.
</p>

<p align="center">
  <a href="https://github.com/salihcimen/kite/releases/latest"><img src="https://img.shields.io/github/v/release/salihcimen/kite?label=indir" alt="Son sürüm"></a>
  <a href="https://github.com/salihcimen/kite/actions/workflows/ci.yml"><img src="https://github.com/salihcimen/kite/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <img src="https://img.shields.io/badge/Windows-10%20%7C%2011-0078D6" alt="Windows 10 ve 11">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84" alt="Android 8.0 ve üstü">
  <a href="LICENSE"><img src="https://img.shields.io/badge/lisans-MIT-blue" alt="MIT lisansı"></a>
</p>

<p align="center">
  <a href="#kurulum">Kurulum</a> ·
  <a href="#özellikler">Özellikler</a> ·
  <a href="#güvenli-mi">Güvenli mi?</a> ·
  <a href="#sık-sorulanlar">Sık sorulanlar</a> ·
  <a href="docs">Belgeler</a> ·
  <a href="README.md">English</a>
</p>

<table align="center">
  <tr>
    <td align="center"><img src="docs/images/tr/match-found.webp" width="140" alt="Kabul et ve Reddet düğmeleriyle maç bulundu ekranı"><br><sub>Maç bulundu</sub></td>
    <td align="center"><img src="docs/images/tr/champ-select.webp" width="140" alt="İptal edilebilen otomatik kilitleme geri sayımıyla şampiyon seçimi"><br><sub>Otomatik kilitleme</sub></td>
    <td align="center"><img src="docs/images/tr/in-game.webp" width="140" alt="Ejder ve baron zamanlayıcılı canlı skor tablosu"><br><sub>Oyunda</sub></td>
    <td align="center"><img src="docs/images/tr/victory.webp" width="140" alt="Sonuç ve LP değişimini gösteren maç sonu ekranı"><br><sub>Maç sonu</sub></td>
    <td align="center"><img src="docs/images/tr/automation.webp" width="140" alt="Telefondaki otomasyon ayarları"><br><sub>Otomasyon</sub></td>
  </tr>
</table>

<p align="center">
  <img src="docs/images/tr/desktop.webp" width="820" alt="Otomatik kabul, yasaklama, seçim, rün ve sihirdar büyüleriyle Kite masaüstü uygulaması">
</p>

Kite iki parçadan oluşur: LoL istemcisinin yanında çalışan küçük bir Windows uygulaması ve bir Android uygulaması. Aynı Wi-Fi'dayken telefon bilgisayara doğrudan bağlanır; başka her yerde şifreli bir aktarıcı üzerinden. İki uygulama da ücretsiz, açık kaynak, Türkçe ve İngilizce.

## Kurulum

1. **Bilgisayarda** [**Kite-Setup.exe**](https://github.com/salihcimen/kite/releases/latest/download/Kite-Setup.exe)'yi indirip çalıştır. Kite sistem tepsisinde açılır. Windows Güvenlik Duvarı sorarsa özel ağlara izin ver.
   > Kurulum dosyası henüz kod imzalı değil, bu yüzden SmartScreen "Windows bilgisayarınızı korudu" diyebilir. **Ek bilgi → Yine de çalıştır**'ı seç. Dosyayı doğrulamak istersen her sürümde SHA-256 özetleri var.
2. **Telefonda** [**Kite.apk**](https://github.com/salihcimen/kite/releases/latest/download/Kite.apk)'yı indirip kur. Android, tarayıcından ya da dosya yöneticinden yüklemeye izin vermeni isteyecek.
3. **Eşleştir:** telefonda **QR KODU OKUT**'a dokun ve masaüstündeki kodu okut. Maç bulundu bildirimleri gelsin diye bildirim izni ver.

Bu kadar. Telefon bilgisayarı hatırlar ve evde de mobil veride de kendiliğinden yeniden bağlanır.

| | Gereksinim |
|---|---|
| Bilgisayar | Windows 10 ya da 11 (64 bit) ve LoL istemcisi |
| Telefon | Android 8.0 ya da üstü |
| Ağ | Aynı Wi-Fi, ya da aktarıcı için iki tarafta da internet |

**Güncelleme:** yeni sürüm çıkınca masaüstü uygulaması haber verir. Telefonda yeni APK'yı eskisinin üstüne kur; eşleşmen ve ayarların kalır.

## Özellikler

**Telefonda**

- **Maç bulundu:** Kabul et ve Reddet düğmeli tam ekran uyarı; kilit ekranından da çalışır.
- **Şampiyon seçimi:** niyet belirt, yasakla, seç ve kilitle; rol, sıra ve şampiyon takası yap; rünleri ve sihirdar büyülerini değiştir.
- **Lobi:** sıra türünü seç, rollerini belirle, kuyruğa gir ya da çık, botlarla özel oyun oyna.
- **Sohbet:** lobi, şampiyon seçimi ve maç sonu grup sohbetleri. Özel mesajlar hiç gösterilmez.
- **Oyunda:** eşyalarla canlı skor tablosu, ejder ve baron zamanlayıcıları, dokunarak başlattığın rakip sihirdar büyüsü sayaçları. Oyundan düşersen telefondan yeniden bağlan.
- **Maçtan sonra:** sonuç, KDA ve LP değişimi; günün sonuçları.
- **Profil:** derece, son maçlar ve maç ayrıntıları.
- İstemci kapalıyken **LoL'ü telefondan başlat**.

**Bilgisayarda** (telefonun kapalıyken de çalışır)

- Her maç bulunduğunda **otomatik kabul**.
- Listenden **otomatik yasaklama**; tüm roller için tek liste ya da her rol için ayrı. Takım arkadaşının oynamak istediği şampiyon atlanır.
- Atanan rolüne göre **otomatik seçim**; telefondan iptal edebilmen ya da kendin seçebilmen için kısa bir beklemeyle.
- **Rünler:** istemcinin önerdiği sayfa ya da her şampiyon için kendi sayfan. Diğer sayfalarına dokunulmaz.
- **Sihirdar büyüleri:** önerilen ya da her rol ve ARAM için kendi seçtiğin ikili.
- Galibiyet, mağlubiyet ve LP ile **günün özeti**.

Hiçbir otomasyon sen açmadan çalışmaz.

## Nasıl çalışır?

LoL istemcisi yalnızca aynı bilgisayardan gelen bağlantıları kabul eder. Masaüstü uygulaması istemciye `127.0.0.1` üzerinden bağlanır ve telefonla arasında köprü olur.

```mermaid
flowchart LR
  phone["Telefon<br/>(Kite)"]
  subgraph pc["Bilgisayarın"]
    desktop["Kite masaüstü"]
    client["LoL istemcisi<br/>(yerel API)"]
    desktop -- "127.0.0.1" --> client
  end
  phone -- "aynı Wi-Fi<br/>şifreli" --> desktop
  phone -. "farklı ağ<br/>şifreli aktarıcı" .-> relay["Aktarıcı<br/>(Cloudflare Worker)"]
  relay -.-> desktop
```

- **Eşleşme:** QR kodda rastgele üretilmiş 256 bitlik bir anahtar var. Sonraki her mesaj, yerel ağda da aktarıcıda da bu anahtarla AES-256-GCM ile şifrelenir.
- **Aktarıcı:** telefon ve bilgisayar farklı ağlardayken şifreli mesajları iletir. İçeriği okuyamaz, hiçbir şey saklamaz. Kapatabilir ya da [kendin kurabilirsin](services/relay).
- **Sınırlı erişim:** telefon yalnızca Kite'ın ihtiyaç duyduğu istemci özelliklerine erişebilir ([liste](docs/lcu-endpoints.md)). Mağaza, ganimet, arkadaşlar ve hesap ayarları eşleşmiş bir telefona bile kapalıdır.

[Mimari](docs/architecture.md) ve [protokol](docs/protocol.md) ayrıntıları [belgelerde](docs) (İngilizce).

## Güvenli mi?

**Hesabın için:** bunu kimse garanti edemez. Kite Riot Games tarafından onaylanmadı ve Riot'a kayıtlı değil; Riot da istemcinin yerel API'sinin üçüncü taraf uygulamalar için resmi olarak desteklenmediğini söylüyor. Bu API'yi kullanan araçlar yaygın, ama Riot kurallarını ya da API'yi istediği zaman değiştirebilir. Kite'ı kullanma riski sana aittir.

Kite'ın [Riot'un geliştirici politikalarına](https://developer.riotgames.com/policies/general) uymak için yaptıkları:

- Yalnızca istemcinin yerel API'sini ve Riot'un resmi, salt okunur [Live Client Data API](https://developer.riotgames.com/docs/lol#game-client-api)'sini kullanır. Oyun belleğini okumaz, kod enjekte etmez, oyun sürecine dokunmaz.
- İstemcinin sana zaten göstermediği hiçbir şeyi göstermez: gizli oyuncu yok, MMR yok, oyundan okunan rakip bekleme süresi yok.
- Politikalar, ürünlerin "oyun kararlarını ortadan kaldırmaması" gerektiğini söylüyor. Bu yüzden her otomasyon varsayılan olarak kapalıdır, senin hazırladığın listelerle çalışır ve otomatik seçim, iptal edebilmen ya da kendin seçebilmen için birkaç saniye bekler.
- Riot'un politikaları rakip bekleme sürelerinin takibini haksız avantaj örneği olarak veriyor. Kite'taki rakip sihirdar büyüsü sayaçları yalnızca sen dokunduğunda başlar; bu sınırdan iyice uzak durmak istersen onları kullanma.

**Bilgisayarın ve verilerin için:** Kite yalnızca senin kullanıcın için kurulur, yönetici izni istemez. Bağlandığı yerler: LoL istemcin, görseller için [CommunityDragon](https://communitydragon.org), şampiyonların hangi rolde oynandığı için Meraki Analytics, her açılışta bir kez güncelleme kontrolü için GitHub ve açık bıraktıysan aktarıcı. Hesap, reklam ya da analiz yok; istemciden okuduğu bilgiler yalnızca senin telefonuna gider. Ayrıntılar ve güvenlik açığı bildirimi için [SECURITY.md](SECURITY.md).

## Sık sorulanlar

**Vanguard ile çalışıyor mu?**
Evet. Kite yalnızca istemcinin yerel API'siyle konuşur, oyun süreciyle hiç etkileşime girmez.

**Telefon ve bilgisayar aynı Wi-Fi'da olmak zorunda mı?**
Hayır. Aynı ağdaysalar doğrudan, değilseler aktarıcı üzerinden bağlanırlar. Telefon ikisi arasında kendiliğinden geçer.

**Telefon mobil veride bağlanamıyor.**
Bazı internet sağlayıcıları varsayılan aktarıcının kullandığı `workers.dev` adreslerini engelliyor. Anlamak için başka bir ağda dene. Sebep buysa aynı Wi-Fi'ı kullan ya da [aktarıcıyı](services/relay) kendi alan adında çalıştır. Diğer çözümler [sorun giderme](docs/troubleshooting.md) sayfasında (İngilizce).

**Telefon kilitliyken maç bulundu bildirimi gelir mi?**
Evet. Kite küçük bir bildirimle arka planda bağlantıyı açık tutar. Bildirimler geç geliyorsa Kite için pil optimizasyonunu kapat.

**Bilgisayar uyku moduna geçerse ne olur?**
Masaüstü uygulaması da uyur, telefon bilgisayarı çevrimdışı gösterir. Kite bilgisayarı uyandıramaz.

**QR kod olmadan bağlanabilir miyim?**
Evet. Telefonda **Kodla bağlan**'a dokun ve masaüstündeki 6 haneli kodu gir. Bu yalnızca aynı ağda çalışır ve şifreli değildir, bu yüzden QR kod daha iyi bir seçim. Kodla bağlanmayı masaüstü ayarlarından kapatabilirsin.

**iPhone ya da Mac?**
Henüz yok. İkisi de [yol haritasında](docs/roadmap.md); yardıma açığız.

**Ücretli mi?**
Hayır. Kite ücretsiz ve MIT lisanslı.

## Geliştirme

Node.js 20 ya da üstü; Android uygulaması için JDK 17 ve Android SDK gerekir. LoL'e ihtiyacın yok: masaüstü uygulamasında lobi, kuyruk, şampiyon seçimi ve bütün bir oyunu oynatan bir simülasyon istemcisi var.

```sh
npm run setup          # bağımlılıkları kur
npm run desktop:mock   # simülasyon istemcisiyle masaüstü uygulaması
npm test               # köprü testleri
npm run lint           # ESLint
```

| Klasör | İçerik |
|---|---|
| [`apps/desktop`](apps/desktop) | Windows uygulaması (Electron) |
| [`apps/mobile`](apps/mobile) | Android uygulaması (Kotlin, Jetpack Compose) |
| [`packages/bridge`](packages/bridge) | LoL istemcisine bağlanır ve telefona hizmet verir; masaüstü uygulaması olmadan da çalışabilir |
| [`services/relay`](services/relay) | İsteğe bağlı aktarıcı (Cloudflare Worker) |
| [`docs`](docs) | Mimari, protokol, istemci uç noktaları, geliştirme rehberi, sorun giderme (İngilizce) |

Katkılara açığız. Önce [CONTRIBUTING.md](CONTRIBUTING.md)'yi oku; sorular ve fikirler için [Discussions](https://github.com/salihcimen/kite/discussions), hatalar için [Issues](https://github.com/salihcimen/kite/issues).

## Lisans

[MIT](LICENSE). Her sürümde nelerin değiştiği [CHANGELOG.md](CHANGELOG.md)'de.

Kite isn't endorsed by Riot Games and doesn't reflect the views or opinions of Riot Games or anyone officially involved in producing or managing Riot Games properties. Riot Games, and all associated properties are trademarks or registered trademarks of Riot Games, Inc.
