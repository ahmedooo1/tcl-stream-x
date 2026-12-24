/**
 * Texts of the app, French by default, Arabic, English, German, Spanish, Turkish and Kurmanji, the same keys and wording as the Android app
 * (generated from its strings.xml), plus a few texts specific to the TV editions. Arabic switches
 * the whole layout to right-to-left, like the Android app.
 */
import { ar, de, en, es, fr, ku, tr } from './strings.gen';

export type Lang = 'fr' | 'ar' | 'en' | 'de' | 'es' | 'tr' | 'ku';

/** The languages of the app, as listed in Settings (native names). */
export const LANGS: [Lang, string][] = [['fr', 'Français'], ['ar', 'العربية'], ['en', 'English'], ['de', 'Deutsch'], ['es', 'Español'], ['tr', 'Türkçe'], ['ku', 'Kurdî (Kurmancî)']];

/** Locale for dates and numbers (Intl): Kurmanji has no Intl data on most TVs, Turkish dates are the closest. */
export const intlLocale = (): string => ({ fr: 'fr-FR', ar: 'ar', en: 'en-GB', de: 'de-DE', es: 'es-ES', tr: 'tr-TR', ku: 'ku' } as Record<Lang, string>)[lang];
export type Key = keyof typeof fr | keyof typeof tvFr;

/** Texts that only exist on the TV editions (Android equivalents use system screens). */
const tvFr = {
  tv_storage_note: 'Les identifiants sont chiffrés sur le téléviseur avec une clé non exportable. Voir la sécurité dans l\'aide.',
  tv_lan_unavailable: 'Envoi depuis le téléphone : non disponible sur ce téléviseur (pas de serveur local pour les applications web).',
  tv_pin_title: 'Code parental',
  tv_pin_enter: 'Saisissez le code à 4 chiffres',
  tv_pin_wrong: 'Code incorrect',
  tv_keyboard_hint: 'OK pour saisir · le clavier du téléviseur s\'ouvre',
  tv_loading: 'Chargement…',
  tv_platform: 'Édition',
  tv_updates_store: 'Les mises à jour de cette édition s\'installent depuis un ordinateur (mode développeur) : voir la page d\'installation.',
  tv_update_available: 'Version %1$s disponible',
  tv_no_results: 'Aucun résultat',
  tv_xtream_note: 'Utilisez uniquement un abonnement auquel vous avez droit. Le mot de passe est chiffré sur le téléviseur (clé WebCrypto non exportable), jamais affiché ni écrit dans les journaux.',
  tv_not_yet: 'Cette section n\'est pas encore disponible dans cette édition.',
  tv_blocked_local: 'Les fichiers de la TV et des clés USB ne sont pas accessibles aux applications web de ce téléviseur.',
  tv_import_running: 'Import en cours…',
  tv_pin_set: 'Code enregistré',
  tv_unlock: 'Déverrouiller',
  tv_set_pin: 'Créer un code',
  tv_update_where: 'Page de téléchargement (scannez le code avec le téléphone) : %1$s',
  tv_update_file: 'Fichier à installer : %1$s',
  tv_update_unsigned: 'Cette version n\'est pas encore signée pour votre téléviseur : signez-la avec votre profil Samsung (voir l\'aide d\'installation).',
  tv_update_how_samsung: 'Installation depuis l\'ordinateur : sdb connect <IP de la TV>, puis tizen install -n StreamX-Samsung.wgt. Vos playlists et réglages sont conservés.',
  tv_update_how_lg: 'Installation depuis l\'ordinateur : ares-install --device tv StreamX-LG.ipk. Vos playlists et réglages sont conservés.',
  tv_lan_import: 'Importer depuis le réseau local : tapez l\'adresse d\'un fichier M3U servi par un ordinateur ou un téléphone du réseau (par exemple http://192.168.1.20:8000/liste.m3u).',
  tv_external: 'Ouvrir dans un autre lecteur : non disponible pour les applications web de ce téléviseur.',
} as const;

const tvAr: Record<keyof typeof tvFr, string> = {
  tv_storage_note: 'بيانات الدخول مشفّرة على التلفاز بمفتاح لا يمكن تصديره. راجع قسم الأمان في المساعدة.',
  tv_lan_unavailable: 'الإرسال من الهاتف غير متاح على هذا التلفاز (لا يوجد خادم محلي لتطبيقات الويب).',
  tv_pin_title: 'رمز الحماية',
  tv_pin_enter: 'أدخل الرمز المكوّن من 4 أرقام',
  tv_pin_wrong: 'رمز غير صحيح',
  tv_keyboard_hint: 'اضغط OK للكتابة · تفتح لوحة مفاتيح التلفاز',
  tv_loading: 'جارٍ التحميل…',
  tv_platform: 'الإصدار',
  tv_updates_store: 'تُثبَّت تحديثات هذا الإصدار من كمبيوتر (وضع المطوّر): راجع صفحة التثبيت.',
  tv_update_available: 'الإصدار %1$s متوفر',
  tv_no_results: 'لا توجد نتائج',
  tv_xtream_note: 'استخدم فقط اشتراكًا يحق لك استخدامه. كلمة المرور مشفّرة على التلفاز (مفتاح WebCrypto لا يمكن تصديره)، ولا تُعرض ولا تُكتب في السجلات.',
  tv_not_yet: 'هذا القسم غير متوفر بعد في هذا الإصدار.',
  tv_blocked_local: 'ملفات التلفاز ومفاتيح USB غير متاحة لتطبيقات الويب على هذا التلفاز.',
  tv_import_running: 'جارٍ الاستيراد…',
  tv_pin_set: 'تم حفظ الرمز',
  tv_unlock: 'فتح القفل',
  tv_set_pin: 'إنشاء رمز',
  tv_update_where: 'صفحة التنزيل (امسح الرمز بالهاتف): %1$s',
  tv_update_file: 'الملف المطلوب تثبيته: %1$s',
  tv_update_unsigned: 'هذا الإصدار غير موقّع بعد لتلفازك: وقّعه بملف Samsung الخاص بك (راجع دليل التثبيت).',
  tv_update_how_samsung: 'التثبيت من الكمبيوتر: sdb connect <عنوان التلفاز> ثم tizen install -n StreamX-Samsung.wgt. تبقى قوائمك وإعداداتك محفوظة.',
  tv_update_how_lg: 'التثبيت من الكمبيوتر: ares-install --device tv StreamX-LG.ipk. تبقى قوائمك وإعداداتك محفوظة.',
  tv_lan_import: 'الاستيراد من الشبكة المحلية: اكتب عنوان ملف M3U يقدّمه كمبيوتر أو هاتف على الشبكة (مثلًا http://192.168.1.20:8000/liste.m3u).',
  tv_external: 'الفتح في مشغّل آخر غير متاح لتطبيقات الويب على هذا التلفاز.',
};

const tvEn: Record<keyof typeof tvFr, string> = {
  "tv_storage_note": "Login details are encrypted on the TV with a non-exportable key. See security in the help.",
  "tv_lan_unavailable": "Send from the phone: not available on this TV (no local server for web apps).",
  "tv_pin_title": "Parental code",
  "tv_pin_enter": "Enter the 4-digit code",
  "tv_pin_wrong": "Wrong code",
  "tv_keyboard_hint": "OK to type · the TV keyboard opens",
  "tv_loading": "Loading…",
  "tv_platform": "Edition",
  "tv_updates_store": "Updates for this edition are installed from a computer (developer mode): see the installation page.",
  "tv_update_available": "Version %1$s available",
  "tv_no_results": "No results",
  "tv_xtream_note": "Only use a subscription you are entitled to. The password is encrypted on the TV (non-exportable WebCrypto key), never shown or written to the logs.",
  "tv_not_yet": "This section is not available in this edition yet.",
  "tv_blocked_local": "Files on the TV and USB drives are not accessible to web apps on this TV.",
  "tv_import_running": "Importing…",
  "tv_pin_set": "Code saved",
  "tv_unlock": "Unlock",
  "tv_set_pin": "Create a code",
  "tv_update_where": "Download page (scan the code with your phone): %1$s",
  "tv_update_file": "File to install: %1$s",
  "tv_update_unsigned": "This version is not signed for your TV yet: sign it with your Samsung profile (see the installation help).",
  "tv_update_how_samsung": "Install from the computer: sdb connect <TV IP>, then tizen install -n StreamX-Samsung.wgt. Your playlists and settings are kept.",
  "tv_update_how_lg": "Install from the computer: ares-install --device tv StreamX-LG.ipk. Your playlists and settings are kept.",
  "tv_lan_import": "Import from the local network: type the address of an M3U file served by a computer or phone on the network (for example http://192.168.1.20:8000/list.m3u).",
  "tv_external": "Open in another player: not available for web apps on this TV."
};

const tvDe: Record<keyof typeof tvFr, string> = {
  "tv_storage_note": "Zugangsdaten werden auf dem Fernseher mit einem nicht exportierbaren Schlüssel verschlüsselt. Siehe Sicherheit in der Hilfe.",
  "tv_lan_unavailable": "Vom Handy senden: auf diesem Fernseher nicht verfügbar (kein lokaler Server für Web-Apps).",
  "tv_pin_title": "Kindersicherungscode",
  "tv_pin_enter": "Gib den 4-stelligen Code ein",
  "tv_pin_wrong": "Falscher Code",
  "tv_keyboard_hint": "OK zum Tippen · die Tastatur des Fernsehers öffnet sich",
  "tv_loading": "Wird geladen…",
  "tv_platform": "Ausgabe",
  "tv_updates_store": "Updates dieser Ausgabe werden von einem Computer installiert (Entwicklermodus): siehe Installationsseite.",
  "tv_update_available": "Version %1$s verfügbar",
  "tv_no_results": "Keine Ergebnisse",
  "tv_xtream_note": "Nutze nur ein Abonnement, zu dem du berechtigt bist. Das Passwort wird auf dem Fernseher verschlüsselt (nicht exportierbarer WebCrypto-Schlüssel) und nie angezeigt oder protokolliert.",
  "tv_not_yet": "Dieser Bereich ist in dieser Ausgabe noch nicht verfügbar.",
  "tv_blocked_local": "Dateien auf dem Fernseher und USB-Sticks sind für Web-Apps auf diesem Fernseher nicht zugänglich.",
  "tv_import_running": "Import läuft…",
  "tv_pin_set": "Code gespeichert",
  "tv_unlock": "Entsperren",
  "tv_set_pin": "Code erstellen",
  "tv_update_where": "Downloadseite (scanne den Code mit dem Handy): %1$s",
  "tv_update_file": "Zu installierende Datei: %1$s",
  "tv_update_unsigned": "Diese Version ist für deinen Fernseher noch nicht signiert: signiere sie mit deinem Samsung-Profil (siehe Installationshilfe).",
  "tv_update_how_samsung": "Installation vom Computer: sdb connect <IP des Fernsehers>, dann tizen install -n StreamX-Samsung.wgt. Deine Playlists und Einstellungen bleiben erhalten.",
  "tv_update_how_lg": "Installation vom Computer: ares-install --device tv StreamX-LG.ipk. Deine Playlists und Einstellungen bleiben erhalten.",
  "tv_lan_import": "Aus dem lokalen Netzwerk importieren: Gib die Adresse einer M3U-Datei ein, die ein Computer oder Handy im Netzwerk bereitstellt (zum Beispiel http://192.168.1.20:8000/liste.m3u).",
  "tv_external": "In einem anderen Player öffnen: für Web-Apps auf diesem Fernseher nicht verfügbar."
};

const tvEs: Record<keyof typeof tvFr, string> = {
  "tv_storage_note": "Las credenciales se cifran en el televisor con una clave no exportable. Consulta la seguridad en la ayuda.",
  "tv_lan_unavailable": "Enviar desde el móvil: no disponible en este televisor (no hay servidor local para aplicaciones web).",
  "tv_pin_title": "Código parental",
  "tv_pin_enter": "Introduce el código de 4 cifras",
  "tv_pin_wrong": "Código incorrecto",
  "tv_keyboard_hint": "OK para escribir · se abre el teclado del televisor",
  "tv_loading": "Cargando…",
  "tv_platform": "Edición",
  "tv_updates_store": "Las actualizaciones de esta edición se instalan desde un ordenador (modo desarrollador): consulta la página de instalación.",
  "tv_update_available": "Versión %1$s disponible",
  "tv_no_results": "Sin resultados",
  "tv_xtream_note": "Usa solo una suscripción a la que tengas derecho. La contraseña se cifra en el televisor (clave WebCrypto no exportable) y nunca se muestra ni se escribe en los registros.",
  "tv_not_yet": "Esta sección aún no está disponible en esta edición.",
  "tv_blocked_local": "Los archivos del televisor y de las memorias USB no son accesibles para las aplicaciones web de este televisor.",
  "tv_import_running": "Importando…",
  "tv_pin_set": "Código guardado",
  "tv_unlock": "Desbloquear",
  "tv_set_pin": "Crear un código",
  "tv_update_where": "Página de descarga (escanea el código con el móvil): %1$s",
  "tv_update_file": "Archivo que instalar: %1$s",
  "tv_update_unsigned": "Esta versión aún no está firmada para tu televisor: fírmala con tu perfil de Samsung (consulta la ayuda de instalación).",
  "tv_update_how_samsung": "Instalación desde el ordenador: sdb connect <IP del televisor> y luego tizen install -n StreamX-Samsung.wgt. Tus listas y ajustes se conservan.",
  "tv_update_how_lg": "Instalación desde el ordenador: ares-install --device tv StreamX-LG.ipk. Tus listas y ajustes se conservan.",
  "tv_lan_import": "Importar desde la red local: escribe la dirección de un archivo M3U servido por un ordenador o un móvil de la red (por ejemplo http://192.168.1.20:8000/lista.m3u).",
  "tv_external": "Abrir en otro reproductor: no disponible para las aplicaciones web de este televisor."
};

const tvTr: Record<keyof typeof tvFr, string> = {
  "tv_storage_note": "Giriş bilgileri televizyonda dışa aktarılamayan bir anahtarla şifrelenir. Yardımdaki güvenlik bölümüne bak.",
  "tv_lan_unavailable": "Telefondan gönderme: bu televizyonda kullanılamaz (web uygulamaları için yerel sunucu yok).",
  "tv_pin_title": "Ebeveyn kodu",
  "tv_pin_enter": "4 haneli kodu gir",
  "tv_pin_wrong": "Yanlış kod",
  "tv_keyboard_hint": "Yazmak için OK · televizyonun klavyesi açılır",
  "tv_loading": "Yükleniyor…",
  "tv_platform": "Sürüm",
  "tv_updates_store": "Bu sürümün güncellemeleri bir bilgisayardan yüklenir (geliştirici modu): kurulum sayfasına bak.",
  "tv_update_available": "%1$s sürümü mevcut",
  "tv_no_results": "Sonuç yok",
  "tv_xtream_note": "Yalnızca hakkın olan bir aboneliği kullan. Şifre televizyonda şifrelenir (dışa aktarılamayan WebCrypto anahtarı), asla gösterilmez ve kayıtlara yazılmaz.",
  "tv_not_yet": "Bu bölüm bu sürümde henüz yok.",
  "tv_blocked_local": "Televizyondaki ve USB belleklerdeki dosyalara bu televizyonun web uygulamaları erişemez.",
  "tv_import_running": "İçe aktarılıyor…",
  "tv_pin_set": "Kod kaydedildi",
  "tv_unlock": "Kilidi aç",
  "tv_set_pin": "Kod oluştur",
  "tv_update_where": "İndirme sayfası (kodu telefonla tara): %1$s",
  "tv_update_file": "Yüklenecek dosya: %1$s",
  "tv_update_unsigned": "Bu sürüm henüz televizyonun için imzalanmadı: Samsung profilinle imzala (kurulum yardımına bak).",
  "tv_update_how_samsung": "Bilgisayardan kurulum: sdb connect <televizyonun IP adresi>, ardından tizen install -n StreamX-Samsung.wgt. Listelerin ve ayarların korunur.",
  "tv_update_how_lg": "Bilgisayardan kurulum: ares-install --device tv StreamX-LG.ipk. Listelerin ve ayarların korunur.",
  "tv_lan_import": "Yerel ağdan içe aktar: ağdaki bir bilgisayarın veya telefonun sunduğu M3U dosyasının adresini yaz (örneğin http://192.168.1.20:8000/liste.m3u).",
  "tv_external": "Başka bir oynatıcıda açma: bu televizyonun web uygulamalarında kullanılamaz."
};

const tvKu: Record<keyof typeof tvFr, string> = {
  "tv_storage_note": "Agahiyên têketinê li ser televizyonê bi mifteyeke ku nayê derxistin tên şîfrekirin. Di alîkariyê de beşa ewlehiyê bibîne.",
  "tv_lan_unavailable": "Ji telefonê şandin: li ser vê televizyonê tune (ji bo sepanên webê serverê herêmî tune).",
  "tv_pin_title": "Koda dêûbavan",
  "tv_pin_enter": "Koda 4 hejmarî binivîse",
  "tv_pin_wrong": "Koda şaş",
  "tv_keyboard_hint": "Ji bo nivîsandinê OK · klavyeya televizyonê vedibe",
  "tv_loading": "Tê barkirin…",
  "tv_platform": "Weşan",
  "tv_updates_store": "Nûkirinên vê weşanê ji komputerekê tên sazkirin (moda pêşdebiran): rûpela sazkirinê bibîne.",
  "tv_update_available": "Guhertoya %1$s heye",
  "tv_no_results": "Encam tune",
  "tv_xtream_note": "Tenê aboneyeke ku mafê te tê de heye bikar bîne. Şîfre li ser televizyonê tê şîfrekirin (mifteya WebCrypto ya ku nayê derxistin), qet nayê nîşandan û di tomaran de nayê nivîsandin.",
  "tv_not_yet": "Ev beş hêj di vê weşanê de tune.",
  "tv_blocked_local": "Pelên li ser televizyonê û bîrbirên USB ji bo sepanên webê yên vê televizyonê nayên gihîştin.",
  "tv_import_running": "Tê hundir…",
  "tv_pin_set": "Kod hat tomarkirin",
  "tv_unlock": "Veke",
  "tv_set_pin": "Kodekê çêke",
  "tv_update_where": "Rûpela daxistinê (kodê bi telefonê bixwîne): %1$s",
  "tv_update_file": "Pelê ku were sazkirin: %1$s",
  "tv_update_unsigned": "Ev guherto hêj ji bo televizyona te nehatiye îmzekirin: bi profîla xwe ya Samsung îmze bike (alîkariya sazkirinê bibîne).",
  "tv_update_how_samsung": "Sazkirin ji komputerê: sdb connect <IP ya televizyonê>, paşê tizen install -n StreamX-Samsung.wgt. Lîste û mîhengên te dimînin.",
  "tv_update_how_lg": "Sazkirin ji komputerê: ares-install --device tv StreamX-LG.ipk. Lîste û mîhengên te dimînin.",
  "tv_lan_import": "Ji tora herêmî têxe hundir: navnîşana pelekê M3U yê ku komputerek an telefonek di torê de pêşkêş dike binivîse (mînak http://192.168.1.20:8000/liste.m3u).",
  "tv_external": "Di lêderekî din de vekirin: ji bo sepanên webê yên vê televizyonê tune."
};

/** Generated Android texts and TV-only texts of each language (French is the fallback). */
const TABLES: Record<Exclude<Lang, 'fr'>, [Partial<Record<string, string>>, Record<string, string>]> = {
  ar: [ar, tvAr], en: [en, tvEn], de: [de, tvDe], es: [es, tvEs], tr: [tr, tvTr], ku: [ku, tvKu],
};

let lang: Lang = 'fr';
const listeners = new Set<() => void>();

export function setLang(l: Lang): void {
  lang = l;
  document.documentElement.lang = l;
  document.documentElement.dir = l === 'ar' ? 'rtl' : 'ltr';
  listeners.forEach((f) => f());
}

export const getLang = (): Lang => lang;
export const isRtl = (): boolean => lang === 'ar';
export const onLangChange = (f: () => void) => { listeners.add(f); return () => listeners.delete(f); };

/** Android-style formatting: %1$s, %2$d, %s, %d, %%. */
export function format(template: string, args: (string | number)[]): string {
  let auto = 0;
  return template.replace(/%(?:(\d+)\$)?([sd%])/g, (_m, idx: string | undefined, type: string) => {
    if (type === '%') return '%';
    const v = idx ? args[Number(idx) - 1] : args[auto++];
    if (v == null) return '';
    return type === 'd' && typeof v === 'number' ? String(Math.trunc(v)) : String(v);
  });
}

export function t(key: Key, ...args: (string | number)[]): string {
  const k = key as string;
  const table = lang === 'fr' ? undefined : TABLES[lang];
  const raw = (table && (table[0][k] ?? table[1][k])) ?? (fr as Record<string, string>)[k] ?? (tvFr as Record<string, string>)[k];
  return format(raw ?? k, args);
}

export const hasKey = (k: string): boolean => k in fr || k in tvFr;
