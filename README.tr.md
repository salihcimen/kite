<p align="center">
  <img src="docs/images/icon.png" width="96" alt="Kite">
</p>

<h1 align="center">Kite</h1>

<p align="center">League of Legends istemcisini telefondan yönet: maçı kabul et, yasakla, seç, rün ve sihirdar büyülerini ayarla.</p>

<p align="center">
  <a href="https://github.com/salihcimen/kite/actions/workflows/ci.yml"><img src="https://github.com/salihcimen/kite/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT lisansı"></a>
  <img src="https://img.shields.io/badge/desktop-Windows-informational" alt="Windows">
  <img src="https://img.shields.io/badge/phone-Android%208%2B-informational" alt="Android 8+">
  <a href="https://github.com/salihcimen/kite/releases"><img src="https://img.shields.io/github/v/release/salihcimen/kite" alt="Son sürüm"></a>
</p>

<p align="center"><a href="README.md">English</a></p>

![Kite masaüstü uygulaması](docs/images/desktop.png)

Kite iki parçadan oluşur: LoL istemcisinin yanında çalışan küçük bir Windows uygulaması ve bir Android uygulaması. Telefon aynı Wi-Fi'da ya da şifreli bir aktarıcı üzerinden her yerden çalışır.

## Özellikler

- **Maç bulundu:** telefondan kabul et ya da reddet; kilit ekranındaki bildirimden de olur.
- **Şampiyon seçimi:** niyet, yasakla, seç ve kilitle; rol, sıra ve şampiyon takası; rünler ve sihirdar büyüleri.
- **Otomasyon** (bilgisayarda çalışır, telefon kapalıyken de):
  - otomatik kabul
  - listeden otomatik yasaklama; tüm roller için tek liste ya da her rol için ayrı
  - atanan rolüne göre otomatik seçim; telefondan iptal edebileceğin kısa bir bekleme ile
  - rünler: istemcinin önerdiği sayfa ya da her şampiyon için kendi hazırladığın sayfa
  - sihirdar büyüleri: önerilen ya da her rol ve ARAM için kendi seçtiğin ikili (ormanda Çarp her zaman kalır)
- **Lobi:** lobi kur, rol tercihlerini seç, kuyruğa gir ve çık, botlu özel oyun.
- **Sohbet:** lobi, şampiyon seçimi ve maç sonu grup sohbetleri. Özel mesajlar gösterilmez.
- **Oyunda:** skor tablosu (KDA, CS, eşyalar), ejder ve baron zamanlayıcıları, dokunarak başlatılan rakip büyü sayaçları, yeniden bağlan.
- **Maçtan sonra:** sonuç, KDA ve LP değişimi; masaüstünde günün özeti.

## Nasıl çalışır?

LoL istemcisi yalnızca aynı bilgisayardan (`127.0.0.1`) gelen bağlantıları kabul eder. Masaüstü uygulaması bu yerel API ile telefonun arasında köprü olur.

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

- **Eşleşme:** masaüstündeki QR kodu telefonla okut. QR kodda rastgele üretilmiş 256 bitlik bir anahtar var; sonraki her mesaj bu anahtarla şifrelenir (AES-256-GCM), yerel ağda da aktarıcıda da.
- **Aktarıcı:** telefon ve bilgisayar farklı ağlardayken şifreli mesajları iletir. İçeriği okuyamaz, hiçbir şey saklamaz. İsteğe bağlıdır; [kendin de kurabilirsin](services/relay).
- **Görseller:** şampiyon ve eşya görselleri [CommunityDragon](https://communitydragon.org)'dan yüklenir.

## Kurulum

1. **Bilgisayar:** [Releases](https://github.com/salihcimen/kite/releases) sayfasından `Kite-Setup-x.y.z.exe`'yi indirip kur. Sistem tepsisinde çalışır. Windows Güvenlik Duvarı sorarsa özel ağlara izin ver. Kurulum dosyası imzalı olmadığı için SmartScreen "Windows bilgisayarınızı korudu" diyebilir: **Ek bilgi → Yine de çalıştır**'ı seç.
2. **Telefon:** aynı sayfadan `Kite-x.y.z.apk`'yı kur (bilinmeyen kaynaklardan yüklemeye izin vermen gerekir).
3. **Eşleştir:** telefonda **QR KODU OKUT**'a dokun ve masaüstündeki kodu okut. Maç bulundu bildirimleri için bildirim izni ver.

Windows 10/11 ve Android 8.0 ya da üstü gerekir. İki uygulama da Türkçe ve İngilizce. Bir sorun mu var? [Sorun giderme](docs/troubleshooting.md) sayfasına bak (İngilizce).

## Güvenlik ve gizlilik

- Kite yalnızca istemcinin yerel API'sini (LCU) ve oyun sırasında Riot'un salt okunur [Live Client Data API](https://developer.riotgames.com/docs/lol#game-client-api)'sini kullanır. Oyun belleğini okumaz, oyuna bir şey enjekte etmez, oyun sürecine dokunmaz.
- Telefon yalnızca Kite'ın ihtiyaç duyduğu istemci işlemlerine erişebilir ([liste](packages/bridge/src/lcu-allow.js)). Eşleşmen başkasının eline geçse bile mağaza, ganimet ve hesap ayarları kapalıdır.
- **Hesabım için güvenli mi?** Bunu kimse garanti edemez. Kite Riot'a kayıtlı değil ve Riot tarafından onaylanmadı. Riot, League istemci API'sinin üçüncü taraf uygulamalar için "resmi olarak desteklenmediğini" söylüyor. Bu API'yi kullanan araçlar yaygın, ama Riot kurallarını ya da API'yi istediği zaman değiştirebilir. Kite'ı kullanma riski sana aittir.
- **[Riot'un geliştirici politikalarıyla](https://developer.riotgames.com/policies/general) karşılaştırma:** Kite yalnızca yerel istemci API'sini ve resmi, salt okunur [Live Client Data API](https://developer.riotgames.com/docs/lol#game-client-api)'sini kullanır. Oyun sürecine dokunmaz ve istemcinin zaten göstermediği hiçbir şeyi göstermez (gizli oyuncu yok, MMR yok). Politikalarda otomatik kabul, yasaklama ya da seçim geçmiyor; ama ürünlerin "oyun kararlarını ortadan kaldırmaması" gerektiği yazıyor. Bu yüzden otomasyon varsayılan olarak kapalıdır, yalnızca senin hazırladığın listelerle çalışır ve iptal etmen için birkaç saniye bekler. Riot'un League politikası, rakip bekleme sürelerinin takibini haksız avantaj örneği olarak veriyor. Kite'taki rakip sihirdar büyüsü sayaçları elle çalışır (büyünün kullanıldığını görünce dokunursun); yine de bu sınırdan uzak durmak istersen onları kullanma.
- Kite'ın bağlandığı yerler: LoL istemcin, CommunityDragon (görseller), Meraki Analytics (şampiyon seçicide hangi şampiyonun hangi rolde oynandığı) GitHub (masaüstü uygulaması her açılışta bir kez yeni sürüm olup olmadığına bakar) ve açık bıraktıysan aktarıcı. Hesap verilerin hiçbir yere gönderilmez.

Şifrelemenin ayrıntıları ve aktarıcının neyi gördüğü [SECURITY.md](SECURITY.md)'de.

## Sık sorulanlar

**Vanguard ile çalışıyor mu?** Evet. Kite istemcinin yerel API'siyle konuşur, oyun süreciyle hiç etkileşime girmez.

**Telefon ve bilgisayar aynı Wi-Fi'da mı olmalı?** Hayır. Aynı ağdaysalar doğrudan, değilseler aktarıcı üzerinden konuşurlar. Telefon ikisi arasında kendiliğinden geçer.

**Aktarıcı çalışmazsa ya da engellenirse?** Yerel bağlantı çalışmaya devam eder. Bazı internet sağlayıcıları `workers.dev` adreslerini engelliyor; bu durumda aynı Wi-Fi'ı kullan ya da [aktarıcıyı](services/relay) kendi alan adında çalıştır.

**Bilgisayar uyku moduna geçerse?** Masaüstü uygulaması da uyur, telefon bilgisayarı çevrimdışı gösterir. Kite bilgisayarı uyandıramaz.

**Telefon uykuya geçerse?** Kite bildirimli bir arka plan bağlantısı tutar, maç bulundu bildirimleri yine gelir.

**QR kod olmadan bağlanabilir miyim?** Evet, masaüstünde gösterilen 6 haneli kodla ("Kodla bağlan"). Bu yalnızca aynı ağda çalışır ve şifreli değildir; QR kodu tercih et.

**iPhone?** Şu an yok.

## Geliştirme

Node.js 20+; Android uygulaması için JDK 17 ve Android SDK gerekir.

```sh
npm run setup          # bağımlılıkları kur
npm test               # köprü testleri
npm run lint           # ESLint
npm run desktop:mock   # simülasyon istemcisiyle masaüstü uygulaması
```

Simülasyon istemcisiyle LoL'ü çalıştırmadan lobi, kuyruk, maç bulundu, şampiyon seçimi ve oyun akışının tamamını deneyebilirsin.

| Klasör | |
|---|---|
| [`apps/desktop`](apps/desktop) | Windows uygulaması (Electron) |
| [`apps/mobile`](apps/mobile) | Android uygulaması (Kotlin, Jetpack Compose) |
| [`packages/bridge`](packages/bridge) | LoL istemcisiyle konuşur, telefona hizmet verir |
| [`services/relay`](services/relay) | İsteğe bağlı aktarıcı (Cloudflare Worker) |
| [`docs`](docs) | Mimari, protokol, LCU uç noktaları, geliştirme rehberi (İngilizce) |

Katkılara açık; ayrıntılar [CONTRIBUTING.md](CONTRIBUTING.md)'de.

## Lisans

[MIT](LICENSE)

Kite isn't endorsed by Riot Games and doesn't reflect the views or opinions of Riot Games or anyone officially involved in producing or managing Riot Games properties. Riot Games, and all associated properties are trademarks or registered trademarks of Riot Games, Inc.
