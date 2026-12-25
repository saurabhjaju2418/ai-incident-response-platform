// i18n: English default (never auto-switch from device locale), mother-tongue picker, RTL.
export const LANGUAGES = [
  ['en','English'],['hi','हिन्दी'],['mr','मराठी'],['ar','العربية'],['ur','اردو'],
  ['es','Español'],['fr','Français'],['de','Deutsch'],['pt','Português'],['ru','Русский'],
  ['zh','简体中文'],['ja','日本語'],['ko','한국어'],['bn','বাংলা'],['ta','தமிழ்'],
  ['te','తెలుగు'],['kn','ಕನ್ನಡ'],['ml','മലയാളം'],['gu','ગુજરાતી'],['pa','ਪੰਜਾਬੀ'],
] as const;
export type Lang = typeof LANGUAGES[number][0];
const RTL = new Set(['ar','ur']);
type Dict = Record<string,string>;
const en:Dict = { title:'Beacon — Incident Ops', signIn:'Sign in with a demo role:', refresh:'Refresh',
  demoAlert:'Send demo alert', logout:'Log out', loading:'Loading… waking backend (free tier cold start can take 2-3 minutes)…',
  noIncidents:'No incidents yet. Send a demo alert.', select:'Select an incident to see its evidence timeline, proposals and audit log.',
  runTriage:'Run triage', propose:'Propose action', actionPh:'Proposed action', whyPh:'Why is this safe?',
  search:'Search', runbooks:'Runbook search (RAG corpus)', evidence:'Evidence timeline', audit:'Audit log',
  proposals:'Response proposals (human approval — never auto-executed)', sample:'Sample data mode — not live.',
  signedIn:'Signed in as', theme:'Theme', language:'Language', gemTheme:'Gem theme', fillBoth:'Fill both fields above — the proposed action and why it is safe — to enable Propose.',
  enterQuery:'Type a runbook search query above (e.g. checkout latency) to enable Search.', approve:'Approve (admin)', reject:'Reject', done:'Done ✓', display:'Language & theme',
  back:'Back to incidents', selected:'Selected', progress:'Incident progress',
  stepTriage:'Triage', stepProposal:'Proposal', stepApprove:'Approve / reject',
  busyReason:'Working… buttons re-enable when this finishes. First request after idle can take 2-3 minutes while the backend wakes.',
  sampleReason:'Sample data cannot be opened — press Refresh and wait for the backend to wake (2-3 minutes), then select a live incident.',
  adminOnly:'Admin only — log out and sign in as Admin (can approve) to approve or reject.',
  responderOnly:'Read-only role — log out and sign in as Responder or Admin to do this.',
  errorFix:'Check you are signed in with a role that can do this, wait for the backend to wake (2-3 minutes after idle), then press Refresh and try again.',
  noProposals:'No proposals yet — run triage above, or propose an action in the form below.',
  noEvidence:'No evidence yet — new evidence appears here as alerts arrive; press Refresh to check again.',
  noAudit:'No audit entries yet — actions you take on this incident will be recorded here.',
  noHits:'No runbook hits — try different words, e.g. a symptom like “latency” or “timeout”, then search again.',
  triageHint:'No triage yet — run triage to get a summary, probable cause and suggested actions.',
  helpTitle:'Help — what is Beacon, in simple words',
  helpWhat:'Beacon is a helper for the team that keeps a website or app running. When something breaks, many warning messages (called alerts) can arrive at once. Beacon groups repeated warnings about the same problem into one clear case, called an incident, so the team can see what happened and decide what to do — instead of reading the same warning again and again.',
  helpWho:'Who uses it: an Admin, who approves or rejects suggested fixes; a Responder, who investigates and suggests fixes; and a Viewer, who can only look and cannot change anything. In this demo, sign in with one of the three demo roles.',
  helpStepsTitle:'How to use it, step by step',
  helpStep1:'Sign in with a demo role. Pick Admin if you want to try approving a suggested fix.',
  helpStep2:'Press “Send demo alert” to create a practice problem. The free demo server may need 2–3 minutes to wake up first; until it answers, the screen shows clearly labelled sample data, which is not live.',
  helpStep3:'Click an incident card in the list to open it.',
  helpStep4:'Read the evidence timeline — the list of warnings and notes about this problem, in time order.',
  helpStep5:'Press “Run triage” to get a simple summary, the likely cause, and suggested fixes — or write your own suggested action and why it is safe, then press “Propose action”.',
  helpStep6:'An Admin presses Approve or Reject. The decision is recorded, but nothing runs by itself — a person still does the fix. Every step is written in the audit log, so anyone can check later who did what.',
  helpExampleTitle:'One example',
  helpExample:'Imagine the checkout page of a shop becomes very slow at night. The monitoring system sends the same “checkout is slow” warning 25 times. Beacon shows one incident, not 25 separate problems. A Responder opens it, runs triage, and gets a summary plus suggested fixes taken from the team guidebooks (runbooks). The Admin approves one suggestion, the team applies it themselves, and the whole story stays in the audit log.',
  helpBackgroundTitle:'What happens in the background, in simple words',
  helpBackground:'Warning messages arrive and Beacon checks whether each one is about a problem it already knows; if yes, it adds it to that incident instead of starting a new one, and a serious warning can raise the incident’s importance level. Triage reads the team guidebooks and suggests fixes with references, so you can check where a suggestion came from. If no AI service is connected, Beacon uses simple built-in rules and labels that honestly — it never pretends an AI answered. Approving a suggestion only records the human decision; Beacon never runs fixes on its own.',
  helpApi:'For other software that talks to Beacon: its addresses start with /api/v1 — that is version 1 of the connection rules. The older /api addresses still work, so existing tools do not break. New tools should use /api/v1.',
  helpLangNote:'This guide is in English for now. If you picked another language above, the rest of the screen uses it where translated and this guide stays in English until it is translated. English is always the starting language; Beacon never switches language on its own.',
};
const T: Partial<Record<Lang,Dict>> = {
  hi:{refresh:'रिफ्रेश',demoAlert:'डेमो अलर्ट भेजें',logout:'लॉग आउट',loading:'लोड हो रहा है…',search:'खोजें',runTriage:'ट्रायज चलाएं',propose:'कार्रवाई प्रस्तावित करें',signIn:'डेमो भूमिका से साइन इन करें:',noIncidents:'अभी कोई घटना नहीं। डेमो अलर्ट भेजें।',theme:'थीम',language:'भाषा',gemTheme:'रत्न थीम'},
  mr:{refresh:'रिफ्रेश',demoAlert:'डेमो अलर्ट पाठवा',logout:'लॉग आउट',loading:'लोड होत आहे…',search:'शोधा',runTriage:'ट्रायज चालवा',propose:'कृती सुचवा',signIn:'डेमो भूमिकेने साइन इन करा:',theme:'थीम',language:'भाषा',gemTheme:'रत्न थीम'},
  ar:{refresh:'تحديث',demoAlert:'إرسال تنبيه تجريبي',logout:'تسجيل الخروج',loading:'جارٍ التحميل…',search:'بحث',runTriage:'تشغيل الفرز',propose:'اقتراح إجراء',signIn:'سجّل الدخول بدور تجريبي:',theme:'المظهر',language:'اللغة',gemTheme:'مظهر الجوهرة'},
  ur:{refresh:'ریفریش',demoAlert:'ڈیمو الرٹ بھیجیں',logout:'لاگ آؤٹ',loading:'لوڈ ہو رہا ہے…',search:'تلاش',runTriage:'ٹرائیج چلائیں',propose:'اقدام تجویز کریں',signIn:'ڈیمو کردار سے سائن ان کریں:',theme:'تھیم',language:'زبان',gemTheme:'جواہر تھیم'},
  es:{refresh:'Actualizar',demoAlert:'Enviar alerta demo',logout:'Cerrar sesión',loading:'Cargando…',search:'Buscar',runTriage:'Ejecutar triaje',propose:'Proponer acción',theme:'Tema',language:'Idioma',gemTheme:'Tema gema'},
  fr:{refresh:'Actualiser',demoAlert:'Envoyer une alerte démo',logout:'Se déconnecter',loading:'Chargement…',search:'Rechercher',runTriage:'Lancer le triage',propose:'Proposer une action',theme:'Thème',language:'Langue',gemTheme:'Thème gemme'},
  de:{refresh:'Aktualisieren',demoAlert:'Demo-Alarm senden',logout:'Abmelden',loading:'Laden…',search:'Suchen',runTriage:'Triage starten',propose:'Aktion vorschlagen',theme:'Design',language:'Sprache',gemTheme:'Edelstein-Design'},
  pt:{refresh:'Atualizar',demoAlert:'Enviar alerta demo',logout:'Sair',loading:'Carregando…',search:'Pesquisar',runTriage:'Executar triagem',propose:'Propor ação',theme:'Tema',language:'Idioma',gemTheme:'Tema gema'},
  ru:{refresh:'Обновить',demoAlert:'Отправить демо-алерт',logout:'Выйти',loading:'Загрузка…',search:'Поиск',runTriage:'Запустить триаж',propose:'Предложить действие',theme:'Тема',language:'Язык',gemTheme:'Тема самоцвета'},
  zh:{refresh:'刷新',demoAlert:'发送演示警报',logout:'退出',loading:'加载中…',search:'搜索',runTriage:'运行分诊',propose:'提出行动',theme:'主题',language:'语言',gemTheme:'宝石主题'},
  ja:{refresh:'更新',demoAlert:'デモアラート送信',logout:'ログアウト',loading:'読み込み中…',search:'検索',runTriage:'トリアージ実行',propose:'アクション提案',theme:'テーマ',language:'言語',gemTheme:'宝石テーマ'},
  ko:{refresh:'새로고침',demoAlert:'데모 알림 보내기',logout:'로그아웃',loading:'로딩 중…',search:'검색',runTriage:'트리아지 실행',propose:'조치 제안',theme:'테마',language:'언어',gemTheme:'보석 테마'},
  bn:{refresh:'রিফ্রেশ',demoAlert:'ডেমো সতর্কতা পাঠান',logout:'লগ আউট',loading:'লোড হচ্ছে…',search:'খুঁজুন',theme:'থিম',language:'ভাষা',gemTheme:'রত্ন থিম'},
  ta:{refresh:'புதுப்பி',demoAlert:'டெமோ எச்சரிக்கை அனுப்பு',logout:'வெளியேறு',loading:'ஏற்றுகிறது…',search:'தேடு',theme:'தீம்',language:'மொழி',gemTheme:'ரத்தின தீம்'},
  te:{refresh:'రిఫ్రెష్',demoAlert:'డెమో హెచ్చరిక పంపండి',logout:'లాగ్ అవుట్',loading:'లోడ్ అవుతోంది…',search:'వెతకండి',theme:'థీమ్',language:'భాష',gemTheme:'రత్న థీమ్'},
  kn:{refresh:'ರಿಫ್ರೆಶ್',demoAlert:'ಡೆಮೊ ಎಚ್ಚರಿಕೆ ಕಳುಹಿಸಿ',logout:'ಲಾಗ್ ಔಟ್',loading:'ಲೋಡ್ ಆಗುತ್ತಿದೆ…',search:'ಹುಡುಕಿ',theme:'ಥೀಮ್',language:'ಭಾಷೆ',gemTheme:'ರತ್ನ ಥೀಮ್'},
  ml:{refresh:'പുതുക്കുക',demoAlert:'ഡെമോ അലേർട്ട് അയയ്ക്കുക',logout:'ലോഗ് ഔട്ട്',loading:'ലോഡ് ചെയ്യുന്നു…',search:'തിരയുക',theme:'തീം',language:'ഭാഷ',gemTheme:'രത്ന തീം'},
  gu:{refresh:'રિફ્રેશ',demoAlert:'ડેમો એલર્ટ મોકલો',logout:'લોગ આઉટ',loading:'લોડ થઈ રહ્યું છે…',search:'શોધો',theme:'થીમ',language:'ભાષા',gemTheme:'રત્ન થીમ'},
  pa:{refresh:'ਰਿਫ੍ਰੈਸ਼',demoAlert:'ਡੈਮੋ ਅਲਰਟ ਭੇਜੋ',logout:'ਲੌਗ ਆਊਟ',loading:'ਲੋਡ ਹੋ ਰਿਹਾ ਹੈ…',search:'ਖੋਜੋ',theme:'ਥੀਮ',language:'ਭਾਸ਼ਾ',gemTheme:'ਰਤਨ ਥੀਮ'},
};
export function initialLang():Lang{
  let s: Lang|null = null; try { s = localStorage.getItem('beacon-lang') as Lang|null; } catch { /* storage blocked */ }
  return s && LANGUAGES.some(([c])=>c===s) ? s : 'en'; // English default, no device-locale switch
}
export function applyLang(l:Lang){
  try { localStorage.setItem('beacon-lang',l); } catch { /* ignore */ }
  document.documentElement.lang=l;
  document.documentElement.dir = RTL.has(l)?'rtl':'ltr';
}
export const t = (l:Lang,k:string)=> T[l]?.[k] ?? en[k] ?? k;
export type Theme = 'beacon'|'dark'|'system'|'day';
export function initialTheme():Theme{
  let s: Theme|null = null; try { s = localStorage.getItem('beacon-theme') as Theme|null; } catch { /* storage blocked */ }
  return s && ['beacon','dark','system','day'].includes(s) ? s : 'beacon';
}
export function applyTheme(th:Theme){
  try { localStorage.setItem('beacon-theme',th); } catch { /* ignore */ }
  const dark = th==='beacon'||th==='dark'||(th==='system'&&matchMedia('(prefers-color-scheme: dark)').matches);
  document.documentElement.dataset.theme = dark?'dark':'day';
  document.documentElement.dataset.themeChoice = th;
}
