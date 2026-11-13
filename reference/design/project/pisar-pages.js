// pisar — screen pages: every state, its artboards and what each artboard is built from.
(function () {
  const TH = [['light', 'InkGouacheLight'], ['night', 'InkGouacheNight'], ['cel', 'BrightCel']];
  const BOTH = [[1280, 800], [960, 600]], REF = [[1280, 800]];
  const st = (st, desc, view, win = {}, content = {}, o = {}) => ({ st, desc, view, win, content, ...o });
  const M = (state, desc) => st(state, desc, 'meeting', {}, { meeting: 'ru', state }, { c960: { meeting: 'en' }, w960: { selected: 'en' } });
  const P = {
    Library: { sizes: BOTH, desc: 'Боковая панель: поиск и список созвонов по датам. Остаётся на месте на всех экранах, кроме онбординга.', states: [
      st('Empty', 'Первый запуск после онбординга. Пустой список и третья точка входа в запись — кнопка «Записать созвон».', 'placeholder', { library: 'empty', selected: '' }, { title: 'Пока тихо', sub: 'Здесь появятся созвоны', note: 'pisar записывает Zoom и Google Meet, не подключаясь к звонку. Всё остаётся на этом Mac.', button: 'Записать созвон' }),
      st('Content', 'Созвоны по датам, выбранный — подложкой chipSel. Поиск по ⌘K.', 'meeting', {}, { meeting: 'ru', state: 'Content' }, { c960: { meeting: 'en' }, w960: { selected: 'en' } }),
      st('Recording', 'Пользователь ушёл читать другой созвон. Идущая запись закреплена первой строкой: точка записи, таймер, источник. Клик возвращает в панель записи.', 'meeting', { recording: true, selected: 'en' }, { meeting: 'en', state: 'Content' }),
      st('SearchResults', 'Поиск по названиям, участникам и тексту. Строка результата показывает фрагмент с меткой, созвон открывается с подсвеченными совпадениями.', 'meeting', { library: 'results' }, { meeting: 'ru', state: 'Find' }),
      st('NoResults', 'Ничего не нашлось: одна строка о том, где искали. Открытый созвон остаётся на месте.', 'meeting', { library: 'noresults' }, { meeting: 'ru', state: 'Content' }, { c960: { meeting: 'en' }, w960: { selected: 'en' } }),
    ] },
    Recording: { sizes: BOTH, desc: 'Лист старта записи и панель идущей записи. Входы: кнопка в заголовке окна, поповер в menu bar, кнопка на Library_Empty. Быстрый старт из menu bar начинает сразу, без листа.', states: [
      st('Setup', 'Лист поверх окна, всё заполнено заранее, Enter начинает запись. Источник — найденное звучащее приложение, микрофон с живым уровнем, название и необязательные ожидаемые участники.', 'meeting', { modal: 'setup', modalState: 'Setup' }, { meeting: 'ru', state: 'Content' }),
      st('SetupNoSource', 'Ни одно приложение не звучит. Лист говорит об этом и оставляет «весь звук системы».', 'meeting', { modal: 'setup', modalState: 'SetupNoSource' }, { meeting: 'ru', state: 'Content' }),
      st('Starting', 'Секунда-две: кнопка занята, уровни ещё пустые, поля заблокированы.', 'meeting', { modal: 'setup', modalState: 'Starting' }, { meeting: 'ru', state: 'Content' }),
      st('StartFailed', 'Нет разрешения или захват не запустился. Причина одной строкой и переход в Settings_PermissionMissing.', 'meeting', { modal: 'setup', modalState: 'StartFailed' }, { meeting: 'ru', state: 'Content' }),
      st('Recording', 'Панель записи в области содержимого: таймер, источник, два уровня, поле участников, стоп. Событие recordStart. Двигаются только точка записи и уровни.', 'recording', { recording: true, selected: 'rec' }, { state: 'Recording' }),
      st('Silent', 'Уровень звонка ровный 10 секунд. macOS не сообщает об отказе и отдаёт тишину, поэтому баннер ведёт к проверке разрешений. Событие captureSilent.', 'recording', { recording: true, selected: 'rec' }, { state: 'Silent' }),
      st('Stopping', 'Запись сохраняется, дальше — Meeting_Processing нового созвона. Событие recordStop.', 'recording', { recording: true, record: 'stopping', selected: 'rec' }, { state: 'Stopping' }),
    ] },
    Meeting: { sizes: BOTH, desc: 'Транскрипт одного созвона и его участники. 1280 × 800 — русский созвон на 202 реплики, 960 × 600 — английский. Артборды живые: прокрутка, hover, Tab и ↑ ↓ по репликам, правая кнопка или ⇧F10 открывают меню, клик по участнику фильтрует реплики.', states: [
      M('Processing', 'Три стадии с прогрессом: распознавание, разделение по голосам, сопоставление с известными голосами. По окончании — событие transcriptReady.'),
      M('Failed', 'Обработка упала. Причина одной строкой, аудио сохранено, повтор продолжает с места сбоя.'),
      M('Content', 'Основное состояние. Реплики одного человека склеены, «Я» — капсула в primary со значком микрофона.'),
      M('AutoNamed', 'Голоса с профилем названы сами. Баннер со стикером и отменой для каждого узнанного.'),
      M('UnnamedSpeakers', 'Остались голоса без имени: баннер и ссылка «Дать имя» у каждой такой реплики. Обе ведут в Speakers_Naming.'),
      M('AddParticipant', 'В шапке ряд участников со стикерами и «+». Лена ожидалась, но не говорила: приглушена, стикер пунктиром. По «+» — то же поле с подсказками.'),
      M('ReassignTurn', 'Контекстное меню реплики: участники созвона и «Новый участник». Так разлепляют двух людей, слипшихся в один голос.'),
      M('Playing', 'Плеер играет, играющая реплика отмечена подложкой и значком волны у времени.'),
      M('Find', 'Поиск внутри созвона, ⌘F. Совпадения — акцентной меткой, текущее — primary с обводкой тушью.'),
      M('AudioDeleted', 'Аудио удалено по сроку хранения. Плеера нет, «Слушать отсюда» недоступно, текст и имена остаются.'),
    ] },
    Speakers: { sizes: REF, desc: 'Участники и профили их голосов. Участник — человек с именем, голос — то, что программа выделила в записи, профиль голоса — запомненный голос участника.', states: [
      st('Empty', 'Участников ещё нет.', 'placeholder', { nav: 'speakers', library: 'empty', selected: '' }, { title: 'Пока никого', sub: 'Участники появятся после созвона', note: 'Голоса, которым вы дадите имя, запомнятся. В следующий раз pisar узнает человека сам.' }),
      st('Content', 'Список участников: стикер, имя, профили голоса, созвоны. У Лены нет профиля — её пока не узнать по голосу.', 'speakers', { nav: 'speakers' }, { state: 'Content' }),
      st('Naming', 'Лист поверх созвона для одного голоса: послушать фрагмент, прочитать реплики, выбрать имя. Кандидаты: ожидаемые без голоса, известные, новое имя. Ещё два выхода: слияние и «пропустить». Выбор меняет все реплики голоса и создаёт профиль — событие speakerNamed.', 'meeting', { modal: 'naming' }, { meeting: 'ru', state: 'UnnamedSpeakers' }),
      st('Merge', 'Подтверждение слияния двух голосов в одного участника. Событие speakerMerged.', 'speakers', { nav: 'speakers', modal: 'merge' }, { state: 'Content' }),
      st('DeleteProfile', 'Подтверждение удаления профиля голоса. Реплики в старых созвонах сохраняют имя.', 'speakers', { nav: 'speakers', modal: 'delete' }, { state: 'Content' }),
    ] },
    Settings: { sizes: REF, desc: 'Звук, модели, хранилище, MCP, вид, разрешения. Строки — ToonListItem и ToonSwitch.', states: [
      st('Default', 'Все разделы, всё работает.', 'settings', { nav: 'settings' }, { state: 'Default' }),
      st('ModelDownloading', 'Модель разделения по голосам загружается: прогресс и объём.', 'settings', { nav: 'settings' }, { state: 'ModelDownloading' }),
      st('McpOff', 'MCP-сервер выключен: одна строка о том, что он даёт.', 'settings', { nav: 'settings' }, { state: 'McpOff' }),
      st('McpOn', 'Адрес и токен с кнопками «копировать», готовый фрагмент конфига, время последнего запроса. Первый запрос за сессию — событие mcpConnected.', 'settings', { nav: 'settings' }, { state: 'McpOn' }),
      st('PermissionMissing', 'Нет доступа к звуку системы. Сюда ведут Recording_StartFailed и Recording_Silent.', 'settings', { nav: 'settings' }, { state: 'PermissionMissing' }),
    ] },
    Onboarding: { sizes: REF, desc: 'Первый запуск: окно без боковой панели, один лист посередине.', states: ['Welcome', 'Microphone', 'SystemAudio', 'ModelDownload', 'TestCapture', 'Denied'].map(s => st(s, {
      Welcome: 'Что делает приложение и где хранит данные.', Microphone: 'Доступ к микрофону: системный запрос появится один раз.', SystemAudio: 'Доступ к звуку системы — так приложение слышит звонок, не подключаясь к нему.',
      ModelDownload: 'Модели распознавания и разделения по голосам загружаются один раз и работают офлайн.', TestCapture: 'Пользователь включает любой звук и видит, что оба уровня живые.', Denied: 'Доступ к звуку системы не дан: где включить его в Системных настройках.' }[s], 'onboarding', { bare: true }, { state: s })) },
    MenuBar: { sizes: REF, desc: 'Значок в menu bar — одноцветный шаблон 18 × 18 pt — и его поповер: старт или стоп, таймер, источник, «Открыть окно». «Записать» здесь начинает сразу, с прошлым источником.', states: [
      st('Idle', 'Записи нет. Значок — контур волны.', 'menubar'), st('Recording', 'Идёт запись: значок залит, рядом таймер. Не заметить нельзя.', 'menubar'), st('Processing', 'Запись обрабатывается: значок с пунктирным кольцом.', 'menubar'),
    ] },
  };
  Object.entries(P).forEach(([screen, S]) => {
    S.states.forEach(x => {
      x.boards = [];
      S.sizes.forEach(([W, H]) => TH.forEach(([th, nm]) => {
        const small = W !== 1280;
        x.boards.push({ id: `${screen}_${x.st}_${nm}${small ? '_960x600' : ''}`, W, H, theme: th, st: x.st, view: x.view, win: { ...x.win, ...(small ? x.w960 || {} : {}) }, content: { ...x.content, ...(small ? x.c960 || {} : {}) } });
      }));
    });
  });
  window.PISAR_PAGES = P;
})();
