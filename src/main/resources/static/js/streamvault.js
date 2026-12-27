/* ==========================================================================
   StreamVault Enterprise Media Operations Portal — Client Engine v2.0
   ========================================================================== */

const NO_THUMB_SVG = "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='640' height='360' viewBox='0 0 640 360'%3E%3Crect fill='%230f172a' width='640' height='360'/%3E%3Ctext x='50%25' y='50%25' dominant-baseline='middle' text-anchor='middle' fill='%2364748b' font-family='sans-serif' font-size='22'%3EStreamVault Preview%3C/text%3E%3C/svg%3E";

const SV = {
    currentView: 'studio',
    currentMeta: null,
    selectedFormatId: 'best_mp4',
    selectedFormatLabel: 'Best Available HD',
    formatTab: 'ALL',
    jobsTimer: null,
    historyCache: [],
    libraryCache: [],
    playlistCache: null,
    charts: {}
};

const VIEW_TITLES = {
    studio: { title: 'Media Studio', sub: 'Analyze, preview, and download across 1,000+ platforms' },
    batch: { title: 'Batch & Live Queue', sub: 'Concurrent multi-threaded download jobs with real-time progress' },
    playlist: { title: 'Playlist Studio', sub: 'Inspect playlists and channels, select videos, and queue in bulk' },
    library: { title: 'Saved Library', sub: 'Organize watch-later bookmarks, tags, and collections' },
    history: { title: 'Download History', sub: 'Search, filter, re-download, and export activity logs' },
    analytics: { title: 'Analytics & Insights', sub: 'Usage telemetry, platform breakdown, and bandwidth trends' },
    api: { title: 'Developer API Portal', sub: 'REST endpoints, request schemas, and live health checks' },
    support: { title: 'Support Center', sub: 'Submit engineering tickets and track resolution status' },
    console: { title: 'System Console', sub: 'Live yt-dlp engine, FFmpeg diagnostics, and JVM metrics' },
    settings: { title: 'Profile & Settings', sub: 'Manage account details, default quality, theme, and security' }
};

document.addEventListener('DOMContentLoaded', () => {
    const savedTheme = localStorage.getItem('sv_theme') || document.documentElement.dataset.theme || 'dark';
    applyTheme(savedTheme, false);

    const urlInput = document.getElementById('studioUrlInput');
    if (urlInput) {
        urlInput.addEventListener('input', () => updatePlatformBadge(urlInput.value));
        urlInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') analyzeVideo();
        });
    }

    const newPwd = document.getElementById('newPwdInput');
    if (newPwd) {
        newPwd.addEventListener('input', updatePasswordStrength);
    }

    document.addEventListener('keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
            e.preventDefault();
            toggleCommandPalette(true);
        }
        if (e.key === 'Escape') {
            toggleCommandPalette(false);
            closeBookmarkModal();
        }
    });

    refreshJobs(true);
    loadQuickStats();
    startJobsPolling();
});

function switchView(viewId) {
    if (!VIEW_TITLES[viewId]) viewId = 'studio';
    SV.currentView = viewId;

    document.querySelectorAll('.view-panel').forEach(p => p.classList.add('hidden'));
    const target = document.getElementById('view-' + viewId);
    if (target) target.classList.remove('hidden');

    document.querySelectorAll('.nav-item[data-view]').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.view === viewId);
    });

    document.getElementById('topbarTitle').textContent = VIEW_TITLES[viewId].title;
    document.getElementById('topbarSub').textContent = VIEW_TITLES[viewId].sub;

    closeMobileSidebar();

    if (viewId === 'batch') refreshJobs(false);
    if (viewId === 'history') loadHistory();
    if (viewId === 'library') loadLibrary();
    if (viewId === 'analytics') loadAnalytics();
    if (viewId === 'console') loadSystemConsole();
    if (viewId === 'support') loadTickets();
}

function toggleMobileSidebar() {
    document.getElementById('sidebar').classList.toggle('open');
    document.getElementById('sidebarBackdrop').classList.toggle('open');
}

function closeMobileSidebar() {
    document.getElementById('sidebar').classList.remove('open');
    document.getElementById('sidebarBackdrop').classList.remove('open');
}

function applyTheme(theme, persistServer = false) {
    document.documentElement.dataset.theme = theme;
    localStorage.setItem('sv_theme', theme);
    const icon = document.getElementById('themeIcon');
    if (icon) {
        icon.className = theme === 'light' ? 'fa-solid fa-moon' : 'fa-solid fa-sun';
    }
    const sel = document.getElementById('prefTheme');
    if (sel) sel.value = theme;

    if (persistServer) {
        fetch('/api/profile/update', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ themePreference: theme })
        }).catch(() => {});
    }
    if (SV.currentView === 'analytics') loadAnalytics();
}

function toggleTheme() {
    const next = document.documentElement.dataset.theme === 'light' ? 'dark' : 'light';
    applyTheme(next, true);
    showToast(`Switched to ${next === 'light' ? 'Light' : 'Dark'} Enterprise theme`, 'info');
}

function showToast(message, type = 'info') {
    const container = document.getElementById('toastContainer');
    if (!container) return;
    const iconMap = {
        success: 'fa-circle-check text-success',
        error: 'fa-circle-exclamation text-danger',
        warning: 'fa-triangle-exclamation text-warning',
        info: 'fa-circle-info text-accent'
    };
    const toast = document.createElement('div');
    toast.className = `toast ${type}`;
    toast.innerHTML = `<i class="fa-solid ${iconMap[type] || iconMap.info}" style="margin-top:2px"></i><div>${escapeHtml(message)}</div>`;
    container.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transition = 'opacity 0.25s ease';
        setTimeout(() => toast.remove(), 260);
    }, 3600);
}

function toggleCommandPalette(show) {
    const modal = document.getElementById('cmdPaletteModal');
    if (!modal) return;
    if (show) {
        modal.classList.remove('hidden');
        const input = document.getElementById('cmdSearchInput');
        input.value = '';
        filterCommands('');
        setTimeout(() => input.focus(), 50);
    } else {
        modal.classList.add('hidden');
    }
}

function filterCommands(q) {
    const query = (q || '').toLowerCase();
    document.querySelectorAll('#cmdPaletteList .cmd-item').forEach(item => {
        item.classList.toggle('hidden', !item.textContent.toLowerCase().includes(query));
    });
}

function detectPlatformName(url) {
    const u = (url || '').toLowerCase();
    if (!u) return '';
    if (u.includes('youtube.com') || u.includes('youtu.be')) return 'YouTube';
    if (u.includes('tiktok.com')) return 'TikTok';
    if (u.includes('instagram.com')) return 'Instagram';
    if (u.includes('twitter.com') || u.includes('x.com')) return 'X / Twitter';
    if (u.includes('facebook.com') || u.includes('fb.watch')) return 'Facebook';
    if (u.includes('tumblr.com')) return 'Tumblr';
    if (u.includes('vimeo.com')) return 'Vimeo';
    if (u.includes('reddit.com') || u.includes('v.redd.it')) return 'Reddit';
    if (u.includes('twitch.tv')) return 'Twitch';
    if (u.includes('dailymotion.com')) return 'Dailymotion';
    if (u.includes('soundcloud.com')) return 'SoundCloud';
    return 'Universal';
}

function updatePlatformBadge(val) {
    const badge = document.getElementById('detectedPlatformBadge');
    if (!badge) return;
    const plat = detectPlatformName(val);
    if (plat && val.trim().length > 8) {
        badge.textContent = plat;
        badge.classList.remove('hidden');
    } else {
        badge.classList.add('hidden');
    }
}

async function pasteToInput(inputId) {
    try {
        const text = await navigator.clipboard.readText();
        const el = document.getElementById(inputId);
        if (el && text) {
            el.value = text.trim();
            if (inputId === 'studioUrlInput') updatePlatformBadge(text);
            showToast('URL pasted from clipboard', 'info');
        }
    } catch {
        showToast('Clipboard access blocked — please press Ctrl+V', 'warning');
    }
}

function clearStudioInput() {
    document.getElementById('studioUrlInput').value = '';
    updatePlatformBadge('');
    document.getElementById('studioError').classList.add('hidden');
    document.getElementById('studioResult').classList.add('hidden');
    const photoRes = document.getElementById('photoResult');
    if (photoRes) photoRes.classList.add('hidden');
}

// ============================================================================
// MEDIA MODE SWITCHER (Video / Stories / Photos / Audio) & PHOTO EXTRACTOR
// ============================================================================

SV.mediaMode = 'video';
SV.currentPhotos = null;
SV.currentLang = localStorage.getItem('sv_lang') || 'en';

const I18N = {
    en: {
        flag: '🇺🇸', code: 'EN', paste: 'Paste', supports: 'Supports:',
        videoTitle: 'Universal <span>Media Acquisition</span> Studio',
        videoSub: 'Paste any public video URL from YouTube, TikTok, Instagram, X, Vimeo, Tumblr, Reddit, or 1,000+ supported platforms.',
        videoPh: 'Paste any public video link (YouTube, TikTok, Instagram, Vimeo…)',
        videoBtn: 'Analyze Stream',
        storyTitle: 'Stories &amp; <span>Reels</span> Downloader',
        storySub: 'Download public stories, shorts, and reels from Instagram, TikTok, Facebook, and YouTube in original HD quality.',
        storyPh: 'Paste a public Story, Reel, or Short URL…',
        storyBtn: 'Fetch Story / Reel',
        photoTitle: 'Photo &amp; <span>Slideshow</span> Downloader',
        photoSub: 'Download high-resolution photos and TikTok / Instagram / Pinterest / Tumblr photo slideshows directly from any public link.',
        photoPh: 'Paste a TikTok photo slideshow or image post URL…',
        photoBtn: 'Extract Photos',
        audioTitle: 'Audio &amp; <span>MP3</span> Extractor',
        audioSub: 'Extract clean MP3, M4A, or lossless WAV audio tracks from videos and music links.',
        audioPh: 'Paste a video or music link to extract audio…',
        audioBtn: 'Extract Audio'
    },
    ur: {
        flag: '🇵🇰', code: 'UR', paste: 'پیسٹ', supports: 'سپورٹ:',
        videoTitle: 'یونیورسل <span>ویڈیو ڈاؤن لوڈر</span> اسٹوڈیو',
        videoSub: 'یوٹیوب، ٹک ٹاک، انسٹاگرام، ایکس یا کسی بھی پبلک لنک سے ایچ ڈی ویڈیو ڈاؤن لوڈ کریں۔',
        videoPh: 'کوئی بھی ویڈیو لنک یہاں پیسٹ کریں…',
        videoBtn: 'تجزیہ کریں',
        storyTitle: 'اسٹوریز اور <span>ریلز</span> ڈاؤن لوڈر',
        storySub: 'انسٹاگرام، ٹک ٹاک اور یوٹیوب کی پبلک اسٹوریز اور ریلز ایچ ڈی میں محفوظ کریں۔',
        storyPh: 'پبلک اسٹوری یا ریل کا لنک پیسٹ کریں…',
        storyBtn: 'اسٹوری حاصل کریں',
        photoTitle: 'تصویر اور <span>سلائیڈ شو</span> ڈاؤن لوڈر',
        photoSub: 'ٹک ٹاک سلائیڈ شو، انسٹاگرام، پنٹریسٹ اور دیگر ایپس سے ہائی کوالٹی تصاویر ڈاؤن لوڈ کریں۔',
        photoPh: 'ٹک ٹاک فوٹو یا کسی پوسٹ کا لنک پیسٹ کریں…',
        photoBtn: 'تصاویر نکالیں',
        audioTitle: 'آڈیو اور <span>MP3</span> ایکسٹریکٹر',
        audioSub: 'کسی بھی ویڈیو لنک سے صاف MP3 یا M4A آڈیو ڈاؤن لوڈ کریں۔',
        audioPh: 'آڈیو کے لیے ویڈیو لنک پیسٹ کریں…',
        audioBtn: 'آڈیو نکالیں'
    },
    ar: {
        flag: '🇸🇦', code: 'AR', paste: 'لصق', supports: 'يدعم:',
        videoTitle: 'استوديو <span>تحميل الفيديو</span> الشامل',
        videoSub: 'الصق أي رابط عام من يوتيوب أو تيك توك أو إنستغرام أو إكس للتحميل بجودة عالية.',
        videoPh: 'الصق رابط الفيديو العام هنا…',
        videoBtn: 'تحليل الرابط',
        storyTitle: 'تحميل <span>القصص والريلز</span>',
        storySub: 'احفظ القصص والريلز العامة من إنستغرام وتيك توك ويوتيوب بجودة HD.',
        storyPh: 'الصق رابط القصة أو الريل…',
        storyBtn: 'جلب القصة',
        photoTitle: 'تحميل <span>الصور والشرائح</span>',
        photoSub: 'حمّل صور وعروض تيك توك وإنستغرام وبينتريست بدقة عالية من أي رابط عام.',
        photoPh: 'الصق رابط صور تيك توك أو المنشور…',
        photoBtn: 'استخراج الصور',
        audioTitle: 'استخراج <span>الصوت و MP3</span>',
        audioSub: 'استخرج ملفات صوتية بصيغة MP3 أو M4A من أي فيديو.',
        audioPh: 'الصق رابط الفيديو لاستخراج الصوت…',
        audioBtn: 'استخراج الصوت'
    },
    es: {
        flag: '🇪🇸', code: 'ES', paste: 'Pegar', supports: 'Soporta:',
        videoTitle: 'Estudio <span>Universal de Descargas</span>',
        videoSub: 'Pega cualquier enlace público de YouTube, TikTok, Instagram, X o Vimeo para descargar en HD.',
        videoPh: 'Pega un enlace de video público…',
        videoBtn: 'Analizar Stream',
        storyTitle: 'Descargador de <span>Stories y Reels</span>',
        storySub: 'Descarga stories, shorts y reels públicos en calidad original HD.',
        storyPh: 'Pega un enlace de Story o Reel…',
        storyBtn: 'Obtener Story',
        photoTitle: 'Descargador de <span>Fotos y Carruseles</span>',
        photoSub: 'Descarga fotos en alta resolución y presentaciones de TikTok, Instagram o Pinterest.',
        photoPh: 'Pega un enlace de fotos o carrusel…',
        photoBtn: 'Extraer Fotos',
        audioTitle: 'Extractor de <span>Audio MP3</span>',
        audioSub: 'Extrae audio MP3, M4A o WAV desde cualquier enlace de video.',
        audioPh: 'Pega un enlace para extraer audio…',
        audioBtn: 'Extraer Audio'
    },
    fr: {
        flag: '🇫🇷', code: 'FR', paste: 'Coller', supports: 'Compatible :',
        videoTitle: 'Studio <span>Universel de Médias</span>',
        videoSub: 'Collez un lien public YouTube, TikTok, Instagram, X ou Vimeo pour télécharger en HD.',
        videoPh: 'Collez un lien vidéo public…',
        videoBtn: 'Analyser le flux',
        storyTitle: 'Téléchargeur de <span>Stories &amp; Reels</span>',
        storySub: 'Téléchargez les stories, shorts et reels publics en HD.',
        storyPh: 'Collez un lien Story ou Reel…',
        storyBtn: 'Charger la Story',
        photoTitle: 'Téléchargeur de <span>Photos &amp; Diaporamas</span>',
        photoSub: 'Téléchargez des photos HD et diaporamas TikTok, Instagram ou Pinterest.',
        photoPh: 'Collez un lien photo ou diaporama…',
        photoBtn: 'Extraire les photos',
        audioTitle: 'Extracteur <span>Audio MP3</span>',
        audioSub: 'Extrayez l’audio MP3, M4A ou WAV depuis vos liens vidéo.',
        audioPh: 'Collez un lien pour extraire l’audio…',
        audioBtn: 'Extraire l’audio'
    },
    hi: {
        flag: '🇮🇳', code: 'HI', paste: 'पेस्ट', supports: 'सपोर्ट:',
        videoTitle: 'यूनिवर्सल <span>मीडिया डाउनलोडर</span> स्टूडियो',
        videoSub: 'YouTube, TikTok, Instagram, X या किसी भी पब्लिक लिंक से HD वीडियो डाउनलोड करें।',
        videoPh: 'कोई भी पब्लिक वीडियो लिंक पेस्ट करें…',
        videoBtn: 'विश्लेषण करें',
        storyTitle: 'स्टोरी और <span>रील्स</span> डाउनलोडर',
        storySub: 'Instagram, TikTok और YouTube की पब्लिक स्टोरी व रील्स HD में सेव करें।',
        storyPh: 'पब्लिक स्टोरी या रील का लिंक पेस्ट करें…',
        storyBtn: 'स्टोरी लाएँ',
        photoTitle: 'फ़ोटो और <span>स्लाइडशो</span> डाउनलोडर',
        photoSub: 'TikTok स्लाइडशो, Instagram, Pinterest से हाई-क्वालिटी फ़ोटो डाउनलोड करें।',
        photoPh: 'TikTok फ़ोटो या किसी पोस्ट का लिंक पेस्ट करें…',
        photoBtn: 'फ़ोटो निकालें',
        audioTitle: 'ऑडियो और <span>MP3</span> एक्सट्रैक्टर',
        audioSub: 'किसी भी वीडियो लिंक से साफ़ MP3 या M4A ऑडियो डाउनलोड करें।',
        audioPh: 'ऑडियो के लिए वीडियो लिंक पेस्ट करें…',
        audioBtn: 'ऑडियो निकालें'
    }
};

function toggleLangMenu(e) {
    if (e) e.stopPropagation();
    const menu = document.getElementById('langMenu');
    if (menu) menu.classList.toggle('hidden');
}

document.addEventListener('click', (e) => {
    const menu = document.getElementById('langMenu');
    const trigger = document.getElementById('langTrigger');
    if (menu && trigger && !trigger.contains(e.target) && !menu.contains(e.target)) {
        menu.classList.add('hidden');
    }
});

function setLanguage(code) {
    if (!I18N[code]) code = 'en';
    SV.currentLang = code;
    localStorage.setItem('sv_lang', code);
    const t = I18N[code];
    const flagEl = document.getElementById('langFlag');
    const codeEl = document.getElementById('langCode');
    if (flagEl) flagEl.textContent = t.flag;
    if (codeEl) codeEl.textContent = t.code;
    const menu = document.getElementById('langMenu');
    if (menu) menu.classList.add('hidden');
    applyHeroStrings();
}

function setMediaMode(mode) {
    SV.mediaMode = mode || 'video';
    document.querySelectorAll('.mode-btn').forEach(btn => {
        btn.classList.toggle('active', btn.dataset.mode === SV.mediaMode);
    });
    const hero = document.getElementById('studioHero');
    if (hero) {
        hero.classList.toggle('mode-photo', SV.mediaMode === 'photo');
    }
    applyHeroStrings();

    if (SV.currentMeta && (SV.mediaMode === 'video' || SV.mediaMode === 'audio')) {
        const targetCat = SV.mediaMode === 'audio' ? 'AUDIO' : 'ALL';
        const tabBtn = document.querySelector(`#formatTabs .tab-btn[data-cat="${targetCat}"]`);
        setFormatTab(targetCat, tabBtn);
    }
}

function applyHeroStrings() {
    const t = I18N[SV.currentLang] || I18N.en;
    const m = SV.mediaMode || 'video';
    const titleEl = document.getElementById('heroTitle');
    const subEl = document.getElementById('heroSubtitle');
    const inputEl = document.getElementById('studioUrlInput');
    const btnEl = document.getElementById('analyzeBtnLabel');
    const pasteEl = document.getElementById('pasteBtnLabel');
    const supportsEl = document.getElementById('supportsLabel');

    if (titleEl) titleEl.innerHTML = t[m + 'Title'] || t.videoTitle;
    if (subEl) subEl.textContent = t[m + 'Sub'] || t.videoSub;
    if (inputEl) inputEl.placeholder = t[m + 'Ph'] || t.videoPh;
    if (btnEl) btnEl.textContent = t[m + 'Btn'] || t.videoBtn;
    if (pasteEl) pasteEl.textContent = t.paste;
    if (supportsEl) supportsEl.textContent = t.supports;
}

document.addEventListener('DOMContentLoaded', () => {
    setLanguage(SV.currentLang);
});

async function analyzeVideo() {
    const input = document.getElementById('studioUrlInput');
    const url = input.value.trim();
    const errBox = document.getElementById('studioError');
    const spinner = document.getElementById('studioSpinner');
    const result = document.getElementById('studioResult');
    const photoResult = document.getElementById('photoResult');

    errBox.classList.add('hidden');
    result.classList.add('hidden');
    if (photoResult) photoResult.classList.add('hidden');

    if (!url || !url.startsWith('http')) {
        errBox.innerHTML = '<i class="fa-solid fa-circle-exclamation"></i> Please enter a valid http/https URL.';
        errBox.classList.remove('hidden');
        return;
    }

    spinner.classList.remove('hidden');
    document.getElementById('btnAnalyze').disabled = true;

    const tryPhotoMode = SV.mediaMode === 'photo' || /\/photo\//i.test(url) || /\.(jpg|jpeg|png|webp|gif)(\?.*)?$/i.test(url);

    try {
        if (tryPhotoMode) {
            await fetchAndRenderPhotos(url);
            return;
        }

        const res = await fetch('/api/video/analyze', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ url })
        });
        const data = await res.json();
        if (!res.ok) {
            const msg = String(data.error || '');
            // Auto-fallback to photo/slideshow extractor for TikTok photo posts & unsupported image links
            if (msg.toLowerCase().includes('not supported') || msg.toLowerCase().includes('unsupported')) {
                await fetchAndRenderPhotos(url);
                return;
            }
            throw new Error(msg || 'Failed to analyze URL.');
        }

        SV.currentMeta = data;
        SV.formatTab = SV.mediaMode === 'audio' ? 'AUDIO' : 'ALL';
        renderStudioResult(data);
        if (SV.mediaMode === 'audio') {
            const audioBtn = document.querySelector('#formatTabs .tab-btn[data-cat="AUDIO"]');
            setFormatTab('AUDIO', audioBtn);
        }
        result.classList.remove('hidden');
        showToast(`Ready: ${data.formats.length} format options extracted`, 'success');
    } catch (err) {
        errBox.innerHTML = `<i class="fa-solid fa-triangle-exclamation"></i> ${escapeHtml(err.message)}`;
        errBox.classList.remove('hidden');
    } finally {
        spinner.classList.add('hidden');
        document.getElementById('btnAnalyze').disabled = false;
    }
}

async function fetchAndRenderPhotos(url) {
    const res = await fetch('/api/media/photos', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ url })
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || 'No downloadable photos found at this URL.');

    SV.currentPhotos = data;
    renderPhotoResult(data);
    document.getElementById('photoResult').classList.remove('hidden');
    showToast(`Extracted ${data.count} photo(s) from ${data.platform}`, 'success');
}

function renderPhotoResult(data) {
    document.getElementById('photoPlatformBadge').textContent = `${data.platform || 'PHOTOS'} • ${data.count} PHOTO${data.count === 1 ? '' : 'S'}`;
    document.getElementById('photoResultTitle').textContent = data.title || 'Extracted Photos';
    document.getElementById('photoResultMeta').textContent = data.uploader ? `Creator: ${data.uploader}` : data.url;

    const grid = document.getElementById('photoGalleryGrid');
    grid.innerHTML = (data.images || []).map((imgUrl, idx) => `
        <div class="photo-card">
            <img src="${escapeAttr(imgUrl)}" alt="Photo ${idx + 1}" loading="lazy" onerror="this.src='${NO_THUMB_SVG}'">
            <div class="photo-card-footer">
                <span>Photo #${idx + 1}</span>
                <button type="button" class="btn btn-primary btn-sm" onclick="downloadSinglePhoto(${idx})">
                    <i class="fa-solid fa-download"></i> Save
                </button>
            </div>
        </div>
    `).join('');
}

function downloadSinglePhoto(idx) {
    if (!SV.currentPhotos || !SV.currentPhotos.images || !SV.currentPhotos.images[idx]) return;
    const imgUrl = SV.currentPhotos.images[idx];
    const title = encodeURIComponent(SV.currentPhotos.title || 'StreamVault_Photo');
    const href = `/api/video/photo-download?url=${encodeURIComponent(imgUrl)}&title=${title}&index=${idx + 1}`;
    const a = document.createElement('a');
    a.href = href;
    a.download = '';
    document.body.appendChild(a);
    a.click();
    a.remove();
    showToast(`Downloading Photo #${idx + 1}…`, 'info');
}

function downloadAllPhotos() {
    if (!SV.currentPhotos || !SV.currentPhotos.images || !SV.currentPhotos.images.length) return;
    SV.currentPhotos.images.forEach((_, idx) => {
        setTimeout(() => downloadSinglePhoto(idx), idx * 550);
    });
    showToast(`Queued ${SV.currentPhotos.images.length} photo downloads`, 'success');
}

function renderStudioResult(meta) {
    document.getElementById('previewThumb').src = meta.thumbnail || NO_THUMB_SVG;
    document.getElementById('previewPlatform').textContent = meta.extractor || 'Universal';
    document.getElementById('previewDuration').textContent = meta.durationText || 'N/A';
    document.getElementById('previewTitle').textContent = meta.title || 'Untitled Video';
    document.getElementById('previewUploader').textContent = meta.uploader || 'Creator';
    document.getElementById('previewViews').textContent = meta.viewCount != null ? formatNumber(meta.viewCount) + ' views' : 'Public Media';
    document.getElementById('previewDate').textContent = meta.uploadDate || '—';
    document.getElementById('previewDesc').textContent = meta.description || 'No description provided by source platform.';

    const subChip = document.getElementById('previewSubBadge');
    subChip.classList.toggle('hidden', !meta.hasSubtitles);

    const defFormat = (meta.formats || []).find(f => f.formatId === document.body.dataset.defaultQuality)
        || (meta.formats || [])[0];
    if (defFormat) {
        SV.selectedFormatId = defFormat.formatId;
        SV.selectedFormatLabel = defFormat.resolution;
    }

    document.querySelectorAll('#formatTabs .tab-btn').forEach(b => {
        b.classList.toggle('active', b.dataset.cat === 'ALL');
    });
    renderFormatCards();
}

function setFormatTab(cat, btn) {
    SV.formatTab = cat;
    document.querySelectorAll('#formatTabs .tab-btn').forEach(b => b.classList.remove('active'));
    if (btn) btn.classList.add('active');
    renderFormatCards();
}

function renderFormatCards() {
    const grid = document.getElementById('formatsGrid');
    if (!SV.currentMeta || !grid) return;
    const formats = (SV.currentMeta.formats || []).filter(f => {
        if (SV.formatTab === 'ALL') return true;
        return (f.category || (f.audioOnly ? 'AUDIO' : 'VIDEO')).toUpperCase() === SV.formatTab;
    });

    if (!formats.length) {
        grid.innerHTML = `<div class="text-muted" style="grid-column:1/-1;padding:12px;">No tracks available in this category for the current video.</div>`;
        return;
    }

    grid.innerHTML = formats.map(f => {
        const selected = f.formatId === SV.selectedFormatId ? 'selected' : '';
        const isRec = f.recommended ? 'rec' : '';
        return `
        <button type="button" class="format-card ${selected}" onclick="selectFormat('${escapeAttr(f.formatId)}','${escapeAttr(f.resolution)}', this)">
            <div class="format-card-top">
                <span class="format-badge ${isRec}">${escapeHtml(f.badge || f.extension.toUpperCase())}</span>
                <i class="fa-solid ${f.category === 'AUDIO' ? 'fa-music' : (f.category === 'SUBTITLE' ? 'fa-closed-captioning' : 'fa-film')} text-muted"></i>
            </div>
            <h4>${escapeHtml(f.resolution)}</h4>
            <p>${escapeHtml(f.label)}</p>
            <div class="format-meta">
                <span>${escapeHtml(f.extension.toUpperCase())} • ${escapeHtml(f.vcodec || f.acodec || 'Auto')}</span>
                <span>${escapeHtml(f.fileSizeText || 'Auto')}</span>
            </div>
        </button>`;
    }).join('');
}

function selectFormat(id, label, el) {
    SV.selectedFormatId = id;
    SV.selectedFormatLabel = label;
    document.querySelectorAll('.format-card').forEach(c => c.classList.remove('selected'));
    if (el) el.classList.add('selected');
}

function toggleAdvancedDrawer() {
    document.getElementById('advancedDrawer').classList.toggle('hidden');
}

function downloadInstant() {
    if (!SV.currentMeta) return;
    const clipStart = (document.getElementById('optClipStart')?.value || '').trim();
    const clipEnd = (document.getElementById('optClipEnd')?.value || '').trim();
    const embedMeta = document.getElementById('optEmbedMeta')?.checked ? 'true' : 'false';

    const params = new URLSearchParams({
        url: SV.currentMeta.sourceUrl,
        formatId: SV.selectedFormatId,
        title: SV.currentMeta.title || '',
        thumbnail: SV.currentMeta.thumbnail || '',
        duration: SV.currentMeta.durationText || '',
        embedMeta
    });
    if (clipStart && clipEnd) {
        params.set('clipStart', clipStart);
        params.set('clipEnd', clipEnd);
    }

    showToast('Starting instant stream download to your Downloads folder…', 'info');
    window.location.href = '/api/video/download?' + params.toString();
    setTimeout(loadQuickStats, 3500);
}

async function queueCurrentVideo() {
    if (!SV.currentMeta) return;
    const payload = {
        url: SV.currentMeta.sourceUrl,
        formatId: SV.selectedFormatId,
        qualityLabel: SV.selectedFormatLabel,
        title: SV.currentMeta.title,
        thumbnail: SV.currentMeta.thumbnail,
        duration: SV.currentMeta.durationText,
        clipStart: (document.getElementById('optClipStart')?.value || '').trim(),
        clipEnd: (document.getElementById('optClipEnd')?.value || '').trim(),
        embedMeta: Boolean(document.getElementById('optEmbedMeta')?.checked)
    };
    try {
        const res = await fetch('/api/jobs/start', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!res.ok) throw new Error('Could not queue download job.');
        showToast('Added to live multi-threaded download queue!', 'success');
        refreshJobs(true);
    } catch (e) {
        showToast(e.message, 'error');
    }
}

function downloadThumbnail() {
    if (!SV.currentMeta || !SV.currentMeta.thumbnail) {
        showToast('No thumbnail available for this video', 'warning');
        return;
    }
    const params = new URLSearchParams({
        url: SV.currentMeta.thumbnail,
        title: SV.currentMeta.title || 'thumbnail'
    });
    window.location.href = '/api/video/thumbnail?' + params.toString();
    showToast('Downloading HD thumbnail…', 'success');
}

function startJobsPolling() {
    if (SV.jobsTimer) clearInterval(SV.jobsTimer);
    SV.jobsTimer = setInterval(() => {
        refreshJobs(true);
    }, 1800);
}

async function refreshJobs(silent = false) {
    try {
        const res = await fetch('/api/jobs');
        if (!res.ok) return;
        const jobs = await res.json();
        const activeCount = jobs.filter(j => j.status === 'DOWNLOADING' || j.status === 'QUEUED').length;

        const sideBadge = document.getElementById('sidebarJobsBadge');
        const topBadge = document.getElementById('topbarJobsBadge');
        if (sideBadge) {
            sideBadge.textContent = activeCount > 0 ? `${activeCount} LIVE` : jobs.length;
            sideBadge.classList.toggle('live', activeCount > 0);
        }
        if (topBadge) {
            topBadge.textContent = activeCount;
            topBadge.classList.toggle('hidden', activeCount === 0);
        }

        if (SV.currentView === 'batch' || !silent) {
            renderJobList(jobs);
        }
    } catch {}
}

function renderJobList(jobs) {
    const container = document.getElementById('jobsContainer');
    if (!container) return;
    if (!jobs.length) {
        container.innerHTML = `<div class="empty-state">
            <i class="fa-solid fa-layer-group"></i>
            <h3>Queue is clear</h3>
            <p>Submit URLs above or queue videos from Media Studio &amp; Playlist Studio.</p>
        </div>`;
        return;
    }

    container.innerHTML = jobs.map(j => {
        const pct = Math.round(j.progress || 0);
        const st = (j.status || 'QUEUED').toLowerCase();
        const barCls = st === 'completed' ? 'done' : (st === 'failed' || st === 'cancelled' ? 'err' : '');
        const isActive = st === 'downloading' || st === 'queued';
        return `
        <div class="job-card">
            <div class="job-card-top">
                <div style="min-width:0;flex:1;">
                    <div class="job-title">${escapeHtml(j.videoTitle || j.videoUrl)}</div>
                    <div class="job-sub">
                        <span><i class="fa-solid fa-hashtag"></i> ${escapeHtml(j.jobId)}</span>
                        <span><i class="fa-solid fa-globe"></i> ${escapeHtml(j.platform || 'Universal')}</span>
                        <span><i class="fa-solid fa-sliders"></i> ${escapeHtml(j.qualityLabel || j.formatId)}</span>
                        <span>${escapeHtml(j.fileSizeText || '—')}</span>
                    </div>
                </div>
                <div style="display:flex;align-items:center;gap:8px;">
                    <span class="status-pill ${st}">${escapeHtml(j.status)}</span>
                    ${st === 'completed' ? `<a class="btn btn-success btn-sm" href="/api/jobs/${encodeURIComponent(j.jobId)}/file"><i class="fa-solid fa-download"></i> Save File</a>` : ''}
                    ${isActive ? `<button class="btn btn-danger btn-sm" onclick="cancelJob('${escapeAttr(j.jobId)}')"><i class="fa-solid fa-stop"></i> Cancel</button>` : ''}
                    <button class="btn btn-secondary btn-sm" onclick="removeJob('${escapeAttr(j.jobId)}')" title="Remove"><i class="fa-solid fa-trash"></i></button>
                </div>
            </div>
            <div class="progress-track">
                <div class="progress-fill ${barCls}" style="width:${pct}%"></div>
            </div>
            <div style="display:flex;justify-content:space-between;font-size:11.5px;color:var(--text-muted);" class="mono">
                <span>${pct}% complete${j.errorMessage ? ' — ' + escapeHtml(j.errorMessage) : ''}</span>
                <span>Speed: ${escapeHtml(j.speed || '—')} &nbsp;|&nbsp; ETA: ${escapeHtml(j.eta || '—')}</span>
            </div>
        </div>`;
    }).join('');
}

async function launchBatchQueue() {
    const raw = (document.getElementById('batchUrlsInput')?.value || '').trim();
    const formatId = document.getElementById('batchFormatSelect')?.value || 'best_mp4';
    const qualityLabel = document.getElementById('batchFormatSelect')?.selectedOptions[0]?.text || formatId;

    const urls = raw.split(/\r?\n/).map(s => s.trim()).filter(s => s.startsWith('http'));
    if (!urls.length) {
        showToast('Paste at least one valid URL (one per line).', 'warning');
        return;
    }

    try {
        const res = await fetch('/api/jobs/batch', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ urls, formatId, qualityLabel })
        });
        const data = await res.json();
        if (!res.ok) throw new Error(data.error || 'Batch queue failed');
        document.getElementById('batchUrlsInput').value = '';
        showToast(`Queued ${data.queued} concurrent download job(s)!`, 'success');
        refreshJobs(false);
    } catch (e) {
        showToast(e.message, 'error');
    }
}

async function cancelJob(jobId) {
    await fetch(`/api/jobs/${encodeURIComponent(jobId)}/cancel`, { method: 'POST' });
    showToast('Download job cancelled', 'warning');
    refreshJobs(false);
}

async function removeJob(jobId) {
    await fetch(`/api/jobs/${encodeURIComponent(jobId)}`, { method: 'DELETE' });
    refreshJobs(false);
}

async function analyzePlaylist() {
    const url = (document.getElementById('playlistUrlInput')?.value || '').trim();
    const spinner = document.getElementById('playlistSpinner');
    const result = document.getElementById('playlistResult');
    if (!url || !url.startsWith('http')) {
        showToast('Enter a valid playlist or channel URL', 'warning');
        return;
    }
    spinner.classList.remove('hidden');
    result.classList.add('hidden');
    try {
        const res = await fetch('/api/video/playlist', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ url })
        });
        const data = await res.json();
        if (!res.ok) throw new Error(data.error || 'Failed to inspect playlist');

        SV.playlistCache = data;
        document.getElementById('plTitle').textContent = data.title || 'Playlist';
        document.getElementById('plMeta').textContent = `${data.extractor || 'Platform'} • ${data.playlistCount} items discovered`;

        const tbody = document.getElementById('playlistTableBody');
        tbody.innerHTML = (data.playlistEntries || []).map(e => `
            <tr>
                <td><input type="checkbox" class="pl-check" checked data-url="${escapeAttr(e.url)}" data-title="${escapeAttr(e.title)}" data-dur="${escapeAttr(e.durationText)}" data-thumb="${escapeAttr(e.thumbnail || '')}"></td>
                <td class="mono text-muted">${e.index}</td>
                <td><strong>${escapeHtml(e.title)}</strong><div class="text-muted" style="font-size:11px;">${escapeHtml(e.uploader || '')}</div></td>
                <td class="mono">${escapeHtml(e.durationText || '—')}</td>
                <td><button class="btn btn-secondary btn-sm" onclick="loadUrlIntoStudio('${escapeAttr(e.url)}')"><i class="fa-solid fa-wand-magic-sparkles"></i> Inspect</button></td>
            </tr>
        `).join('');
        result.classList.remove('hidden');
        showToast(`Loaded ${data.playlistCount} videos from playlist`, 'success');
    } catch (e) {
        showToast(e.message, 'error');
    } finally {
        spinner.classList.add('hidden');
    }
}

function toggleAllPlaylistChecks(checked) {
    document.querySelectorAll('.pl-check').forEach(cb => cb.checked = checked);
}

async function queueSelectedPlaylist() {
    const selected = [...document.querySelectorAll('.pl-check:checked')].map(cb => ({
        url: cb.dataset.url,
        title: cb.dataset.title,
        duration: cb.dataset.dur,
        thumbnail: cb.dataset.thumb
    }));
    if (!selected.length) {
        showToast('Select at least one playlist video', 'warning');
        return;
    }
    const formatId = document.getElementById('plFormatSelect')?.value || 'best_mp4';
    const qualityLabel = document.getElementById('plFormatSelect')?.selectedOptions[0]?.text || formatId;

    const res = await fetch('/api/jobs/batch', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ urls: selected, formatId, qualityLabel })
    });
    const data = await res.json();
    if (res.ok) {
        showToast(`Queued ${data.queued} videos from playlist!`, 'success');
        switchView('batch');
    } else {
        showToast(data.error || 'Failed to queue playlist', 'error');
    }
}

function loadUrlIntoStudio(url) {
    switchView('studio');
    document.getElementById('studioUrlInput').value = url;
    updatePlatformBadge(url);
    analyzeVideo();
}

function openBookmarkModal(prefill = null) {
    const modal = document.getElementById('bookmarkModal');
    document.getElementById('bmUrl').value = prefill?.sourceUrl || '';
    document.getElementById('bmTitle').value = prefill?.title || '';
    document.getElementById('bmThumb').value = prefill?.thumbnail || '';
    document.getElementById('bmPlatform').value = prefill?.extractor || '';
    document.getElementById('bmDuration').value = prefill?.durationText || '';
    document.getElementById('bmTags').value = (prefill?.tags || []).slice(0, 3).join(', ');
    document.getElementById('bmNotes').value = '';
    modal.classList.remove('hidden');
}

function closeBookmarkModal() {
    document.getElementById('bookmarkModal')?.classList.add('hidden');
}

async function submitBookmark(e) {
    e.preventDefault();
    const payload = {
        url: document.getElementById('bmUrl').value.trim(),
        title: document.getElementById('bmTitle').value.trim(),
        thumbnail: document.getElementById('bmThumb').value.trim(),
        platform: document.getElementById('bmPlatform').value.trim() || detectPlatformName(document.getElementById('bmUrl').value),
        duration: document.getElementById('bmDuration').value.trim(),
        collectionName: document.getElementById('bmCollection').value,
        tags: document.getElementById('bmTags').value.trim(),
        notes: document.getElementById('bmNotes').value.trim()
    };
    const res = await fetch('/api/library', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
    });
    if (res.ok) {
        closeBookmarkModal();
        showToast('Saved to your StreamVault Library!', 'success');
        if (SV.currentView === 'library') loadLibrary();
        loadQuickStats();
    } else {
        showToast('Could not save bookmark', 'error');
    }
}

async function loadLibrary() {
    const res = await fetch('/api/library');
    if (!res.ok) return;
    SV.libraryCache = await res.json();
    renderLibrary();
}

function renderLibrary() {
    const grid = document.getElementById('libraryGrid');
    if (!grid) return;
    const filterCol = document.getElementById('libCollectionFilter')?.value || 'ALL';
    const q = (document.getElementById('libSearchInput')?.value || '').toLowerCase();

    const items = SV.libraryCache.filter(item => {
        const matchCol = filterCol === 'ALL' || (item.collectionName || 'Watch Later') === filterCol;
        const matchQ = !q || (item.title || '').toLowerCase().includes(q) || (item.tags || '').toLowerCase().includes(q);
        return matchCol && matchQ;
    });

    if (!items.length) {
        grid.innerHTML = `<div class="empty-state" style="grid-column:1/-1;">
            <i class="fa-regular fa-bookmark"></i>
            <h3>No saved items yet</h3>
            <p>Bookmark videos from Media Studio or add a custom link to build your collection.</p>
        </div>`;
        return;
    }

    grid.innerHTML = items.map(item => `
        <div class="lib-card">
            <img class="lib-thumb" src="${escapeAttr(item.thumbnailUrl || NO_THUMB_SVG)}" alt="">
            <div class="lib-body">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                    <span class="format-badge">${escapeHtml(item.collectionName || 'Watch Later')}</span>
                    <span class="mono text-muted" style="font-size:11px;">${escapeHtml(item.platform || 'Universal')}</span>
                </div>
                <h4>${escapeHtml(item.title)}</h4>
                ${item.tags ? `<div style="font-size:11px;color:var(--accent);">#${escapeHtml(item.tags.replace(/,\s*/g, ' #'))}</div>` : ''}
                ${item.notes ? `<div style="font-size:11.5px;color:var(--text-muted);">${escapeHtml(item.notes)}</div>` : ''}
                <div style="display:flex;gap:8px;margin-top:auto;padding-top:10px;">
                    <button class="btn btn-primary btn-sm" style="flex:1;" onclick="loadUrlIntoStudio('${escapeAttr(item.videoUrl)}')"><i class="fa-solid fa-play"></i> Open</button>
                    <button class="btn btn-danger btn-sm" onclick="deleteBookmark(${item.id})"><i class="fa-solid fa-trash"></i></button>
                </div>
            </div>
        </div>
    `).join('');
}

async function deleteBookmark(id) {
    const res = await fetch(`/api/library/${id}`, { method: 'DELETE' });
    if (res.ok) {
        showToast('Removed from library', 'info');
        loadLibrary();
        loadQuickStats();
    }
}

async function loadHistory() {
    const q = encodeURIComponent((document.getElementById('histSearch')?.value || '').trim());
    const platform = encodeURIComponent(document.getElementById('histPlatform')?.value || 'ALL');
    const type = encodeURIComponent(document.getElementById('histType')?.value || 'ALL');
    const res = await fetch(`/api/history?q=${q}&platform=${platform}&type=${type}`);
    if (!res.ok) return;
    SV.historyCache = await res.json();
    renderHistoryTable();
}

function renderHistoryTable() {
    const tbody = document.getElementById('historyTableBody');
    const countLabel = document.getElementById('historyCountLabel');
    if (!tbody) return;
    if (countLabel) countLabel.textContent = `${SV.historyCache.length} records`;

    if (!SV.historyCache.length) {
        tbody.innerHTML = `<tr><td colspan="8"><div class="empty-state"><i class="fa-solid fa-clock-rotate-left"></i><h3>No history records match</h3><p>Downloaded videos and audio tracks appear here automatically.</p></div></td></tr>`;
        return;
    }

    tbody.innerHTML = SV.historyCache.map(h => {
        const dt = h.downloadedAt ? h.downloadedAt.replace('T', ' ').substring(0, 16) : '—';
        const st = (h.status || 'COMPLETED').toLowerCase();
        return `
        <tr>
            <td>
                <strong>${escapeHtml(h.videoTitle)}</strong>
                <div class="mono text-muted" style="font-size:11px;max-width:290px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${escapeHtml(h.videoUrl)}</div>
            </td>
            <td><span class="format-badge">${escapeHtml(h.platform || 'Universal')}</span></td>
            <td class="mono">${escapeHtml(h.mediaType || 'VIDEO')}</td>
            <td>${escapeHtml(h.qualityLabel || h.formatSelected)}</td>
            <td class="mono">${escapeHtml(h.fileSizeText || '—')}</td>
            <td><span class="status-pill ${st}">${escapeHtml(h.status || 'COMPLETED')}</span></td>
            <td class="mono text-muted" style="white-space:nowrap;">${escapeHtml(dt)}</td>
            <td style="white-space:nowrap;">
                <button class="btn btn-secondary btn-sm" title="Re-analyze" onclick="loadUrlIntoStudio('${escapeAttr(h.videoUrl)}')"><i class="fa-solid fa-rotate-right"></i></button>
                <button class="btn btn-secondary btn-sm" title="Copy URL" onclick="copyText('${escapeAttr(h.videoUrl)}')"><i class="fa-regular fa-copy"></i></button>
                <button class="btn btn-danger btn-sm" title="Delete" onclick="deleteHistoryRow(${h.id})"><i class="fa-solid fa-trash"></i></button>
            </td>
        </tr>`;
    }).join('');
}

async function deleteHistoryRow(id) {
    const res = await fetch(`/api/history/${id}`, { method: 'DELETE' });
    if (res.ok) {
        showToast('History entry deleted', 'info');
        loadHistory();
        loadQuickStats();
    }
}

async function clearAllHistory() {
    if (!confirm('Clear your entire download history? This cannot be undone.')) return;
    const res = await fetch('/api/history/clear', { method: 'DELETE' });
    if (res.ok) {
        showToast('Download history cleared', 'success');
        loadHistory();
        loadQuickStats();
    }
}

async function loadQuickStats() {
    try {
        const res = await fetch('/api/analytics');
        if (!res.ok) return;
        const data = await res.json();
        setText('studioStatTotal', data.totalDownloads);
        setText('studioStatVolume', data.totalVolumeText);
        setText('studioStatSaved', data.savedItems);
        setText('studioStatRate', data.successRate + '%');
    } catch {}
}

async function loadAnalytics() {
    const res = await fetch('/api/analytics');
    if (!res.ok) return;
    const data = await res.json();

    setText('anTotal', data.totalDownloads);
    setText('anVolume', data.totalVolumeText);
    setText('anRate', data.successRate + '%');
    setText('anSaved', data.savedItems);

    if (typeof Chart === 'undefined') return;
    const isLight = document.documentElement.dataset.theme === 'light';
    const gridColor = isLight ? 'rgba(15,23,42,0.08)' : 'rgba(148,163,184,0.12)';
    const textColor = isLight ? '#475569' : '#94a3b8';

    destroyChart('trend');
    const trendCtx = document.getElementById('trendChart');
    if (trendCtx) {
        SV.charts.trend = new Chart(trendCtx, {
            type: 'line',
            data: {
                labels: Object.keys(data.dailyTrend || {}),
                datasets: [{
                    label: 'Downloads',
                    data: Object.values(data.dailyTrend || {}),
                    borderColor: '#6366f1',
                    backgroundColor: 'rgba(99, 102, 241, 0.16)',
                    fill: true,
                    tension: 0.35,
                    borderWidth: 2.5,
                    pointRadius: 4,
                    pointBackgroundColor: '#06b6d4'
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: { legend: { display: false } },
                scales: {
                    x: { grid: { color: gridColor }, ticks: { color: textColor } },
                    y: { beginAtZero: true, grid: { color: gridColor }, ticks: { color: textColor, precision: 0 } }
                }
            }
        });
    }

    destroyChart('platform');
    const platCtx = document.getElementById('platformChart');
    if (platCtx) {
        const entries = Object.entries(data.byPlatform || {});
        SV.charts.platform = new Chart(platCtx, {
            type: 'doughnut',
            data: {
                labels: entries.length ? entries.map(e => e[0]) : ['No Data'],
                datasets: [{
                    data: entries.length ? entries.map(e => e[1]) : [1],
                    backgroundColor: ['#6366f1', '#06b6d4', '#10b981', '#f59e0b', '#f43f5e', '#8b5cf6'],
                    borderWidth: 0
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: '64%',
                plugins: { legend: { position: 'bottom', labels: { color: textColor, boxWidth: 12 } } }
            }
        });
    }

    destroyChart('type');
    const typeCtx = document.getElementById('typeChart');
    if (typeCtx) {
        const tEntries = Object.entries(data.byType || { VIDEO: 0, AUDIO: 0, SUBTITLE: 0 });
        SV.charts.type = new Chart(typeCtx, {
            type: 'bar',
            data: {
                labels: tEntries.map(e => e[0]),
                datasets: [{
                    label: 'Count',
                    data: tEntries.map(e => e[1]),
                    backgroundColor: ['#6366f1', '#10b981', '#06b6d4', '#f59e0b'],
                    borderRadius: 8
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: { legend: { display: false } },
                scales: {
                    x: { grid: { display: false }, ticks: { color: textColor } },
                    y: { beginAtZero: true, grid: { color: gridColor }, ticks: { color: textColor, precision: 0 } }
                }
            }
        });
    }
}

function destroyChart(key) {
    if (SV.charts[key]) {
        SV.charts[key].destroy();
        delete SV.charts[key];
    }
}

async function loadSystemConsole() {
    const res = await fetch('/api/system/status');
    if (!res.ok) return;
    const s = await res.json();
    setText('sysYtDlp', s.ytDlpVersion);
    setText('sysFfmpeg', s.ffmpegAvailable ? 'Available' : 'Not Installed');
    setText('sysJava', 'Java ' + s.javaVersion);
    setText('sysUptime', s.uptime);
    setText('sysOs', s.osName);
    setText('sysCores', s.cpuCores + ' vCPU');
    setText('sysThreads', s.activeThreads + ' active');
    setText('sysUsers', s.totalUsers);
    setText('sysRecords', s.totalHistoryRecords);
    setText('sysBookmarks', s.totalSavedBookmarks);
    setText('sysTickets', s.totalSupportTickets);
    setText('sysHeapText', `${s.heapUsedMb} MB / ${s.heapMaxMb} MB (${s.heapPercent}%)`);
    const bar = document.getElementById('sysHeapBar');
    if (bar) bar.style.width = Math.min(100, s.heapPercent) + '%';
    const ffBadge = document.getElementById('sysFfmpegBadge');
    if (ffBadge) {
        ffBadge.className = `status-pill ${s.ffmpegAvailable ? 'online' : 'warning'}`;
        ffBadge.textContent = s.ffmpegAvailable ? 'ENABLED' : 'OPTIONAL';
    }
}

async function testHealthApi() {
    const box = document.getElementById('apiTestOutput');
    box.classList.remove('hidden');
    box.textContent = 'Requesting GET /api/system/status ...';
    try {
        const res = await fetch('/api/system/status');
        const json = await res.json();
        box.textContent = JSON.stringify(json, null, 2);
        showToast('Live API responded 200 OK', 'success');
    } catch (e) {
        box.textContent = 'Error: ' + e.message;
    }
}

async function loadTickets() {
    const res = await fetch('/api/support/tickets');
    if (!res.ok) return;
    const tickets = await res.json();
    const tbody = document.getElementById('ticketsTableBody');
    if (!tbody) return;
    if (!tickets.length) {
        tbody.innerHTML = `<tr><td colspan="5"><div class="empty-state"><i class="fa-regular fa-life-ring"></i><h3>No support tickets</h3><p>Need help or want a platform added? Submit a ticket on the left.</p></div></td></tr>`;
        return;
    }
    tbody.innerHTML = tickets.map(t => {
        const st = (t.status || 'OPEN').toLowerCase();
        return `<tr>
            <td class="mono">${escapeHtml(t.ticketRef || ('SV-' + t.id))}</td>
            <td><strong>${escapeHtml(t.subject)}</strong><div class="text-muted" style="font-size:11.5px;">${escapeHtml(t.message)}</div></td>
            <td><span class="format-badge">${escapeHtml(t.priority || 'NORMAL')}</span></td>
            <td><span class="status-pill ${st}">${escapeHtml(t.status || 'OPEN')}</span></td>
            <td>${t.status !== 'RESOLVED' ? `<button class="btn btn-secondary btn-sm" onclick="resolveTicket(${t.id})"><i class="fa-solid fa-check"></i> Resolve</button>` : '<span class="text-muted">Closed</span>'}</td>
        </tr>`;
    }).join('');
}

async function submitTicket(e) {
    e.preventDefault();
    const payload = {
        subject: document.getElementById('ticketSubject').value.trim(),
        priority: document.getElementById('ticketPriority').value,
        message: document.getElementById('ticketMessage').value.trim()
    };
    const res = await fetch('/api/support/tickets', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
    });
    if (res.ok) {
        const t = await res.json();
        document.getElementById('ticketSubject').value = '';
        document.getElementById('ticketMessage').value = '';
        showToast(`Ticket ${t.ticketRef || ''} submitted!`, 'success');
        loadTickets();
    } else {
        showToast('Could not submit ticket', 'error');
    }
}

async function resolveTicket(id) {
    const res = await fetch(`/api/support/tickets/${id}/status`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status: 'RESOLVED' })
    });
    if (res.ok) {
        showToast('Ticket marked as resolved', 'success');
        loadTickets();
    }
}

async function saveProfile(e) {
    e.preventDefault();
    const payload = {
        displayName: document.getElementById('profDisplayName').value.trim(),
        email: document.getElementById('profEmail').value.trim(),
        phoneNumber: document.getElementById('profPhone').value.trim(),
        birthdate: document.getElementById('profBirthdate').value,
        defaultQuality: document.getElementById('prefQuality').value,
        themePreference: document.getElementById('prefTheme').value
    };
    const res = await fetch('/api/profile/update', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
    });
    const data = await res.json();
    if (res.ok) {
        applyTheme(data.themePreference, false);
        setText('topbarUserName', data.displayName);
        setText('topbarAvatar', data.avatarInitials);
        document.body.dataset.defaultQuality = data.defaultQuality;
        showToast('Profile and preferences saved!', 'success');
    } else {
        showToast(data.error || 'Could not update profile', 'error');
    }
}

async function updatePassword(e) {
    e.preventDefault();
    const payload = {
        currentPassword: document.getElementById('curPwdInput').value,
        newPassword: document.getElementById('newPwdInput').value
    };
    const res = await fetch('/api/profile/password', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
    });
    const data = await res.json();
    if (res.ok) {
        document.getElementById('curPwdInput').value = '';
        document.getElementById('newPwdInput').value = '';
        updatePasswordStrength();
        showToast('Password updated securely with BCrypt!', 'success');
    } else {
        showToast(data.error || 'Password update failed', 'error');
    }
}

function updatePasswordStrength() {
    const val = document.getElementById('newPwdInput')?.value || '';
    const bar = document.getElementById('pwdStrengthBar');
    if (!bar) return;
    let score = 0;
    if (val.length >= 6) score += 30;
    if (val.length >= 10) score += 25;
    if (/[A-Z]/.test(val) && /[0-9]/.test(val)) score += 25;
    if (/[^A-Za-z0-9]/.test(val)) score += 20;
    bar.style.width = score + '%';
    bar.className = 'progress-fill ' + (score >= 75 ? 'done' : (score >= 40 ? '' : 'err'));
}

function setText(id, val) {
    const el = document.getElementById(id);
    if (el) el.textContent = val;
}

function formatNumber(n) {
    if (n >= 1_000_000) return (n / 1_000_000).toFixed(1) + 'M';
    if (n >= 1_000) return (n / 1_000).toFixed(1) + 'K';
    return String(n);
}

function copyText(text) {
    navigator.clipboard.writeText(text)
        .then(() => showToast('Copied to clipboard', 'success'))
        .catch(() => showToast('Copy failed', 'warning'));
}

function escapeHtml(str) {
    return String(str ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function escapeAttr(str) {
    return String(str ?? '').replace(/"/g, '&quot;').replace(/'/g, '&#039;');
}
