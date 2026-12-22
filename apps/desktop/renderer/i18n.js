'use strict';
/*
 * Desktop UI languages. Turkish is the source text in index.html and app.js; EN maps it to English.
 * translateDom() swaps static text once at startup, L() is used for text built at runtime.
 * Keep the English wording in line with the phone app and the League client's English terms.
 */
const LANG = (window.kite && window.kite.lang && window.kite.lang()) || 'tr';
document.documentElement.lang = LANG;

const EN = {
  // window, navigation
  'Ana sayfa': 'Home', 'ANA SAYFA': 'HOME', 'CİHAZLAR': 'DEVICES', 'AYARLAR': 'SETTINGS',
  'Bağlı telefonlar': 'Connected phones', 'İnternet bağlantısı': 'Internet connection', 'Başlatılıyor': 'Starting',
  'Yardım': 'Help', 'Küçült': 'Minimize', 'Kapat': 'Close', 'BAĞLANTILAR': 'CONNECTIONS', 'Telefon bağla': 'Connect a phone',
  'KAPALI': 'OFF', 'HAZIR': 'READY', 'BAĞLANIYOR': 'CONNECTING', 'SİHİRDAR': 'SUMMONER',
  'İstemci kapalı': 'Client closed', 'Simülasyon': 'Simulation', 'Çevrimiçi': 'Online',
  'Yerel ağ üzerinden': 'Over local network', 'İnternet üzerinden': 'Over the internet', 'TELEFONLAR': 'PHONES',
  'Henüz bağlı telefon yok. Eşleştirmek için ana sayfadaki kodu okut.': 'No phones connected yet. Scan the code on the home page to pair.',
  'TAKIMIN': 'YOUR TEAM', 'Telefon': 'Phone', 'Bot': 'Bot', 'Oyuncu': 'Player', 'Özel oyun': 'Custom game', 'Lobide': 'In lobby',
  'Sen': 'You', 'Takım arkadaşı': 'Teammate', 'Seçiyor…': 'Picking…', ' (niyet)': ' (intent)',
  // today panel
  'BUGÜN': 'TODAY', 'Bugün henüz maç yok.': 'No games today yet.',
  'Maçların bittikçe sonuç ve LP değişimi burada görünür.': 'Results and LP changes show up here as your games end.',
  'ZAFER': 'VICTORY', 'BOZGUN': 'DEFEAT', 'Oyun': 'Game', 'G': 'W', 'M': 'L',
  // welcome
  'HOŞ GELDİN': 'WELCOME', 'Başlamak için iki adım': 'Two steps to get started', "League of Legends'ı aç": 'Open League of Legends',
  'İstemci açılınca kendiliğinden bağlanırım.': 'I connect on my own once the client is open.',
  'İSTEMCİYİ AÇ': 'OPEN CLIENT', 'AÇILIYOR…': 'OPENING…', 'BAĞLANDI': 'CONNECTED', 'Telefonunu bağla': 'Connect your phone',
  'Telefondaki uygulamada': 'In the phone app, tap', 'QR KODU OKUT': 'SCAN QR CODE', "'a dokun ve bu kodu okut.": ' and scan this code.',
  'Telefonsuz devam et': 'Continue without a phone',
  'Simülasyon istemcisi bağlı.': 'Simulated client connected.', 'İstemci açık ve bağlı.': 'Client is open and connected.',
  'Riot Client üzerinden açılıyor; hazır olunca kendiliğinden bağlanırım.': 'Opening through the Riot Client; I connect on my own when it is ready.',
  'Buradan açabilirsin; açılınca kendiliğinden bağlanırım.': 'You can open it here; I connect on my own once it is open.',
  'İstemci başlatılamadı': 'Could not start the client', 'Riot Client bulunamadı': 'Riot Client not found',
  // phases
  'ANA EKRAN': 'HOME SCREEN', 'İstemci hazır': 'Client ready', 'Telefonundan kuyruk seçip lobi kurabilirsin.': 'Pick a queue and set up a lobby from your phone.',
  'LOBİ': 'LOBBY', 'Lobidesin': "You're in a lobby", 'Rolleri, sohbeti ve kuyruğu telefonundan da yönetebilirsin.': 'You can also manage roles, chat and the queue from your phone.',
  'KUYRUKTA': 'IN QUEUE', 'Maç aranıyor': 'Finding a match', 'Maç bulunduğunda telefonuna bildirim gelir.': 'Your phone gets a notification when a match is found.',
  'MAÇ BULUNDU': 'MATCH FOUND', 'Maç bulundu!': 'Match found!', 'Telefonundan ya da istemciden kabul et.': 'Accept from your phone or the client.',
  'ŞAMPİYON SEÇİMİ': 'CHAMP SELECT', 'Şampiyon seçimi': 'Champ select', 'Yasakla, seç; rünlerini ve büyülerini telefonundan ayarla.': 'Ban, pick, and set your runes and spells from your phone.',
  'YÜKLENİYOR': 'LOADING', 'Oyun başlıyor': 'Game starting', 'İyi şanslar, Sihirdar.': 'Good luck, Summoner.',
  'OYUNDA': 'IN GAME', 'Oyundasın': "You're in game", 'Maç bitince sonuç ekranı telefonuna da gelir.': 'The results screen also shows on your phone when the game ends.',
  'YENİDEN BAĞLAN': 'RECONNECT', 'Oyun devam ediyor': 'Game in progress', 'Oyuna geri dönmen gerekiyor.': 'You need to get back into the game.',
  'MAÇ SONU': 'POST-GAME', 'İstatistikler bekleniyor': 'Waiting for stats', 'Maç bitti': 'Game over', 'Maç sonu sohbeti telefonunda da görünür.': 'Post-game chat also shows on your phone.',
  'Maç bulundu': 'Match found', 'Şampiyon seçiminde': 'In champ select', 'Oyun yükleniyor': 'Game loading', 'Maç sonu': 'Post-game', 'Kuyrukta': 'In queue', 'Oyunda': 'In game',
  'Şampiyon seçimi sürüyor': 'Champ select in progress', ' · maç aranıyor': ' · finding a match', 'Lobi': 'Lobby', 'oyuncu': 'players',
  // positions, tiers, queues, maps
  'Üst': 'Top', 'Orman': 'Jungle', 'Orta': 'Mid', 'Alt': 'Bot', 'Destek': 'Support', 'Fark etmez': 'Fill',
  'ÜST': 'TOP', 'ORMAN': 'JUNGLE', 'ORTA': 'MID', 'ALT': 'BOT', 'DESTEK': 'SUPPORT', 'TÜM ROLLER': 'ALL ROLES', 'Tüm roller': 'All roles', 'TÜMÜ': 'ALL',
  'Demir': 'Iron', 'Bronz': 'Bronze', 'Gümüş': 'Silver', 'Altın': 'Gold', 'Platin': 'Platinum', 'Zümrüt': 'Emerald', 'Elmas': 'Diamond',
  'Usta': 'Master', 'Büyükusta': 'Grandmaster', 'Şampiyon': 'Challenger', 'DERECESİZ': 'UNRANKED',
  'Özel Oyun': 'Custom Game', 'Seçmeli Normal': 'Normal Draft', 'Dereceli Tek/Çift': 'Ranked Solo/Duo', 'Kapalı Seçim': 'Blind Pick',
  'Dereceli Esnek': 'Ranked Flex', 'Tam Gaz': 'Swiftplay', 'Hızlı Oyun': 'Quickplay', 'Yapay Zekâ': 'Co-op vs. AI', 'Hepsi Bir': 'One for All',
  'Nexus Kuşatması': 'Nexus Blitz', 'Nihai Büyü Kitabı': 'Ultimate Spellbook', 'ARAM: Şamata': 'ARAM: Mayhem', 'Antrenman': 'Practice',
  // automation
  'OTOMASYON AÇIK': 'AUTOMATION ON', 'Otomatik Kabul': 'Auto Accept', 'Otomatik Yasaklama': 'Auto Ban', 'Otomatik Seçim': 'Auto Pick',
  'ROLÜN': 'YOUR ROLE', 'Kilitlemeden önce bekle': 'Wait before locking in', 'Rünler': 'Runes', 'ÖNERİLEN': 'RECOMMENDED',
  'ŞAMPİYONA ÖZEL': 'PER CHAMPION', 'Sihirdar Büyüleri': 'Summoner Spells', 'KENDİ SEÇİMİM': 'MY CHOICE',
  'EKLE': 'ADD', 'Kaldır': 'Remove', 'Şampiyon ekle': 'Add champion', 'Düzenle': 'Edit',
  'İstemcinin önerdiği sihirdar büyülerini seçer. Sihirdar Atılışı her zamanki tuşunda kalır.': "Picks the client's recommended summoner spells. Flash stays on its usual key.",
  'Ormanda Çarp zorunludur': 'Smite is required in the jungle',
  'Şampiyonun için kendi hazırladığın sayfa kullanılır. Sayfası olmayan şampiyonlarda önerilen sayfa kurulur.': "Uses the page you made for your champion. Champions without one get the recommended page.",
  'İstemcinin şampiyonun için önerdiği hazır rün sayfasını kullanır.': "Uses the client's recommended rune page for your champion.",
  'Rün bilgileri istemciden alınamadı': 'Could not get rune data from the client',
  'RÜN SAYFASI': 'RUNE PAGE', 'İSTATİSTİK PARÇALARI': 'STAT SHARDS', 'KAYDET': 'SAVE', 'SİL': 'DELETE', 'VAZGEÇ': 'CANCEL',
  'RÜN SAYFASI HAZIRLANACAK ŞAMPİYON': 'CHAMPION FOR A RUNE PAGE', 'YASAKLANACAK ŞAMPİYON': 'CHAMPION TO BAN', 'ŞAMPİYON EKLE': 'ADD CHAMPION',
  'Favoriler': 'Favorites', 'Şampiyon ara': 'Search champions', 'KAPAT': 'CLOSE', 'Sonuç yok': 'No results', 'Şampiyon listesi yükleniyor…': 'Loading champions…',
  // phone page
  'TELEFONU BAĞLA': 'CONNECT PHONE', 'Telefonundan oyunu yönet: lobi, maç kabulü, şampiyon seçimi, rünler ve sohbet.': 'Run the game from your phone: lobby, accepting matches, champ select, runes and chat.',
  'NASIL BAĞLANIR?': 'HOW TO CONNECT', "Kite'ı telefona kur": 'Install Kite on your phone', 'Uygulamayı aç; ilk ekranda eşleştirme seçenekleri çıkar.': 'Open the app; the pairing options are on the first screen.',
  "QR İLE EŞLEŞTİR'e dokun": 'Tap PAIR WITH QR', 'Soldaki kodu okut. Bir kez yeterli; sonra kendiliğinden bağlanır.': 'Scan the code on the left. Once is enough; it reconnects on its own.',
  'Her yerden kullan': 'Use it anywhere', "Aynı Wi‑Fi'de doğrudan, farklı ağda şifreli internet bağlantısıyla çalışır.": 'Direct on the same Wi‑Fi, over an encrypted internet connection elsewhere.',
  'BAĞLI TELEFONLAR': 'CONNECTED PHONES', 'YENİ KOD OLUŞTUR': 'NEW CODE', 'Elle bağlantı bilgileri': 'Manual connection details',
  'Bilgisayar': 'Computer', 'Yerel adres': 'Local address', 'Bağlı telefon yok': 'No phones connected', 'Kodu okuttuğunda burada görünür': 'Phones show up here after scanning the code',
  'Bağlı · yerel ağ': 'Connected · local network', 'Bağlı · internet': 'Connected · internet',
  'YENİ KOD': 'NEW CODE', 'Yeni bir eşleşme kodu oluşturulsun mu? Yeni telefonlar yeni kodu okutur.': 'Create a new pairing code? New phones will scan the new code.',
  'OLUŞTUR': 'CREATE', 'Yeni kod oluşturuldu': 'New code created',
  'EŞLEŞMEYİ SIFIRLA': 'RESET PAIRING', 'Daha önce bağlanan tüm telefonların bağlantısı kesilir ve yeni kodu okutmaları gerekir.': 'Every phone paired before is disconnected and has to scan the new code.',
  'SIFIRLA': 'RESET', 'Eşleşme sıfırlandı': 'Pairing reset',
  // settings
  'GENEL': 'GENERAL', 'Uygulama': 'App', 'BAĞLANTI': 'CONNECTION', 'SES': 'SOUND', 'HAKKINDA': 'ABOUT',
  'BAŞLANGIÇ': 'STARTUP', "Windows açılınca Kite'ı başlat": 'Start Kite with Windows', 'Arka planda, sistem tepsisinde sessizce başlar': 'Starts quietly in the system tray',
  'Kapatınca sistem tepsisine küçült': 'Minimize to tray on close', 'Pencere kapansa da telefon bağlantısı sürer': 'Phones stay connected when the window is closed',
  'Oyun başlayınca küçült': 'Minimize when a game starts', 'Maç süresince pencere görev çubuğunda bekler': 'The window waits in the taskbar during the game',
  'PENCERE BOYUTU': 'WINDOW SIZE', 'Arayüz aynı kalır, yalnızca ölçeklenir': 'The layout stays the same, only scaled',
  'DİL': 'LANGUAGE', 'Sistem dili': 'System language', 'Değişince pencere yeniden yüklenir': 'The window reloads when you change it',
  'İNTERNET': 'INTERNET', 'Farklı ağlardan bağlantıya izin ver': 'Allow connections from other networks',
  'Telefon başka bir ağdayken uçtan uca şifreli bağlantıyla erişir': 'Phones on another network connect over an end-to-end encrypted link',
  'Aktarıcı adresi': 'Relay address',
  'Kendi aktarıcını kurduysan adresini yaz; boş bırakırsan varsayılan kullanılır. Değişince telefonlar yeni kodu okutmalı.': 'If you host your own relay, enter its address; leave empty for the default. Phones must scan the new code after a change.',
  'YEREL AĞ': 'LOCAL NETWORK', 'Kodla bağlanmaya izin ver': 'Allow connecting with a code',
  'QR okutamayan telefonlar için 6 haneli kod. Şifresizdir; ortak ağlarda kapat': 'A 6-digit code for phones that cannot scan the QR. Not encrypted; turn it off on shared networks',
  'Yerel ağda görünür ol': 'Be visible on the local network', 'Telefonlar bilgisayarı ağda kendiliğinden bulur': 'Phones find this computer on the network by themselves',
  'EŞLEŞME': 'PAIRING', 'Eşleşmeyi sıfırlarsan daha önce bağlanan telefonlar yeni kodu okutmak zorunda kalır.': 'If you reset pairing, phones paired before have to scan the new code.',
  'ARAYÜZ SESLERİ': 'INTERFACE SOUNDS', 'Arayüz seslerini çal': 'Play interface sounds', 'Sesler bilgisayarındaki League of Legends kurulumundan okunur': 'Sounds are read from your League of Legends install',
  'Ses düzeyi': 'Volume', 'Sürüm': 'Version', 'Yeni sürüm': 'New version', 'İNDİR': 'DOWNLOAD', 'Yeni sürüm var:': 'New version available:', 'Şifreleme': 'Encryption', 'AES‑256‑GCM, uçtan uca': 'AES‑256‑GCM, end to end',
  'SORUN GİDERME': 'TROUBLESHOOTING', 'Bir sorun yaşarsan kayıt dosyasını destek talebine ekleyebilirsin.': 'If something goes wrong, you can attach the log file to your issue.',
  'KAYITLARI AÇ': 'OPEN LOGS', 'VERİ KLASÖRÜ': 'DATA FOLDER', 'TAMAM': 'OK',
  "Kite, Riot Games tarafından onaylanmamıştır ve Riot Games'in ya da League of Legends'ın yapımında veya yönetiminde yer alan kişilerin görüşlerini yansıtmaz. League of Legends ve Riot Games, Riot Games, Inc.'in ticari markalarıdır.":
    "Kite isn't endorsed by Riot Games and doesn't reflect the views or opinions of Riot Games or anyone officially involved in producing or managing Riot Games properties. Riot Games, and all associated properties are trademarks or registered trademarks of Riot Games, Inc.",
  // help, confirm
  'NASIL KULLANILIR?': 'HOW TO USE', 'Kite istemciyi kendiliğinden bulur ve bağlanır.': 'Kite finds the client and connects on its own.',
  'Telefonu eşleştir': 'Pair your phone', 'Ana sayfadaki ya da TELEFON sekmesindeki kodu telefondaki uygulamayla okut.': 'Scan the code on the home page or the DEVICES tab with the phone app.',
  'Telefondan oyna': 'Play from your phone', 'Lobi kur, maçı kabul et, şampiyonunu seç; bilgisayar başında olmana gerek yok.': "Set up a lobby, accept the match, pick your champion; you don't need to be at your desk.",
  'Otomasyonu ayarla': 'Set up automation', 'Ana sayfadan kabul, yasaklama ve seçimi senin yerine yapmasını sağla.': 'From the home page, let it accept, ban and pick for you.',
  'EMİN MİSİN?': 'ARE YOU SURE?', 'ONAYLA': 'CONFIRM',
};

/** Text in the current language. Strings that are not in the table (names, numbers) pass through. */
function L(s) {
  if (LANG !== 'en' || typeof s !== 'string') return s;
  return Object.prototype.hasOwnProperty.call(EN, s) ? EN[s] : s;
}
/** Translates every string value of a table (arrays too), e.g. the phase titles. */
function Lmap(o) {
  if (Array.isArray(o)) return o.map(Lmap);
  if (o && typeof o === 'object') return Object.fromEntries(Object.entries(o).map(([k, v]) => [k, Lmap(v)]));
  return L(o);
}
/** Swaps the static Turkish text in the page for English. Runs once, before app.js. */
function translateDom(root = document.body) {
  if (LANG !== 'en') return;
  const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
  for (let n = walker.nextNode(); n; n = walker.nextNode()) {
    if (n.parentElement && /^(SCRIPT|STYLE)$/.test(n.parentElement.tagName)) continue;
    const raw = n.nodeValue; const key = raw.replace(/\s+/g, ' ').trim();
    if (key && L(key) !== key) n.nodeValue = raw.replace(raw.trim(), L(key));
  }
  for (const el of root.querySelectorAll('[title],[placeholder],[aria-label],[data-name]')) {
    for (const a of ['title', 'placeholder', 'aria-label', 'data-name']) if (el.hasAttribute(a)) el.setAttribute(a, L(el.getAttribute(a)));
  }
}
translateDom();
