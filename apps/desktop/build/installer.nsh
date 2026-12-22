; Kite installer: dark theme in League colors, English and Turkish text.
; electron-builder includes this file automatically as build/installer.nsh.
; Texts use numeric language ids (1033 English, 1055 Turkish) so they work before MUI loads the languages.

; header and welcome/finish page background (same tone as installerHeader.bmp)
!define MUI_BGCOLOR "0A1428"
!define MUI_TEXTCOLOR "F0E6D2"
!define MUI_HEADER_TRANSPARENT_TEXT
!define MUI_WELCOMEFINISHPAGE_BITMAP_NOSTRETCH
!define MUI_UNWELCOMEFINISHPAGE_BITMAP_NOSTRETCH

BrandingText "Kite ${VERSION}"

LangString KiteWelcomeTitle 1033 "Welcome to Kite"
LangString KiteWelcomeTitle 1055 "Kite'a hoş geldin"
LangString KiteWelcomeText 1033 "Kite lets you run the League of Legends client from your phone: join a queue, accept the match, ban and pick, set up your runes.$\r$\n$\r$\nA small bridge app runs on this computer and waits quietly in the system tray. Auto accept, ban and pick keep working here even when your phone is off.$\r$\n$\r$\nClick Next to continue."
LangString KiteWelcomeText 1055 "Kite, League of Legends istemcini telefonundan yönetmeni sağlar: kuyruğa gir, maçı kabul et, yasakla ve seç, rünlerini kur.$\r$\n$\r$\nBu bilgisayarda küçük bir köprü uygulaması çalışır ve sistem tepsisinde sessizce bekler. Otomatik kabul, yasaklama ve seçim telefonun kapalıyken bile burada çalışır.$\r$\n$\r$\nDevam etmek için İleri'ye tıkla."
LangString KiteFinishTitle 1033 "Setup complete"
LangString KiteFinishTitle 1055 "Kurulum tamamlandı"
LangString KiteFinishText 1033 "Kite is installed.$\r$\n$\r$\nWhen you open it you'll see a QR code. Scan it with Kite on your phone and the two pair automatically."
LangString KiteFinishText 1055 "Kite bilgisayarına kuruldu.$\r$\n$\r$\nUygulamayı açınca ekranda bir QR kod göreceksin. Telefonundaki Kite ile okut; ikisi otomatik olarak eşleşir."
LangString KiteRunText 1033 "Start Kite now"
LangString KiteRunText 1055 "Kite'ı şimdi başlat"
LangString KiteUnTitle 1033 "Uninstalling Kite"
LangString KiteUnTitle 1055 "Kite kaldırılıyor"
LangString KiteUnText 1033 "Kite will be removed from this computer. The phone app won't be able to connect to it anymore.$\r$\n$\r$\nYour settings and match history are kept; reinstall and you pick up where you left off.$\r$\n$\r$\nClick Next to continue."
LangString KiteUnText 1055 "Kite bu bilgisayardan kaldırılacak. Telefonundaki uygulama bu bilgisayara artık bağlanamaz.$\r$\n$\r$\nAyarların ve maç geçmişin silinmez; yeniden kurarsan kaldığın yerden devam eder.$\r$\n$\r$\nDevam etmek için İleri'ye tıkla."

!macro customWelcomePage
  !define MUI_WELCOMEPAGE_TITLE "$(KiteWelcomeTitle)"
  !define MUI_WELCOMEPAGE_TITLE_3LINES
  !define MUI_WELCOMEPAGE_TEXT "$(KiteWelcomeText)"
  !insertmacro MUI_PAGE_WELCOME
!macroend

; Finish page: starts the app through its exe (opening it through the shortcut fails with
; "not found" on some systems) and makes the checkbox text readable on the dark background.
!macro customFinishPage
  Function StartApp
    ${if} ${isUpdated}
      StrCpy $1 "--updated"
    ${else}
      StrCpy $1 ""
    ${endif}
    ; open as the normal user even when installed as administrator
    ${StdUtils.ExecShellAsUser} $0 "$appExe" "open" "$1"
  FunctionEnd
  !define MUI_FINISHPAGE_TITLE "$(KiteFinishTitle)"
  !define MUI_FINISHPAGE_TITLE_3LINES
  !define MUI_FINISHPAGE_TEXT "$(KiteFinishText)"
  !define MUI_FINISHPAGE_RUN
  !define MUI_FINISHPAGE_RUN_TEXT "$(KiteRunText)"
  !define MUI_FINISHPAGE_RUN_FUNCTION "StartApp"
  !define MUI_PAGE_CUSTOMFUNCTION_SHOW FinishShow
  !insertmacro MUI_PAGE_FINISH
  ; ($mui.FinishPage.Run exists only once the page is added, so the function lives here)
  Function FinishShow
    ; with the theme off the checkbox accepts a text color
    StrCpy $0 $mui.FinishPage.Run
    System::Call 'uxtheme::SetWindowTheme(p r0, w " ", w " ")'
    SetCtlColors $0 F0E6D2 0A1428
  FunctionEnd
!macroend

!macro customUnWelcomePage
  !define MUI_WELCOMEPAGE_TITLE "$(KiteUnTitle)"
  !define MUI_WELCOMEPAGE_TEXT "$(KiteUnText)"
  !insertmacro MUI_UNPAGE_WELCOME
!macroend
