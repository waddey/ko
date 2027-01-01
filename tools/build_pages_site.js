#!/usr/bin/env node
/**
 * Syncs version metadata in index.html + sitemap.xml and pre-renders static
 * localized pages (<outDir>/<lang>/index.html) with self-referencing canonical
 * URLs, localized Open Graph / JSON-LD metadata, and translated body content.
 *
 * Usage:
 *   node tools/build_pages_site.js <siteDir> [--version v1.5.2] [--sync-only]
 */
const fs = require('fs');
const path = require('path');

const LANGS = ['en', 'es', 'fr', 'de', 'pt', 'it', 'ja', 'ko', 'zh', 'ru'];
const OG_LOCALE = {
  en: 'en_US',
  es: 'es_ES',
  fr: 'fr_FR',
  de: 'de_DE',
  pt: 'pt_BR',
  it: 'it_IT',
  ja: 'ja_JP',
  ko: 'ko_KR',
  zh: 'zh_CN',
  ru: 'ru_RU',
};
const DYNAMIC_KEYS = [
  'meta_title', 'meta_desc', 'sfx_off', 'sfx_on', 'lang_auto',
  'hero_badge', 'hero_dl', 'cta_beta', 'hud_play_game', 'hud_exit_game',
  'crt_off', 'crt_on', 'game_cap', 'game_over', 'game_retry', 'konami_toast',
  'copy_btn', 'copied_btn',
  'chart_pss_ko_meta', 'chart_pss_native_meta', 'chart_pss_glqt_meta', 'chart_pss_baseline_meta',
  'chart_heap_ko_meta', 'chart_heap_native_meta', 'chart_heap_glqt_meta', 'chart_heap_baseline_meta',
];

function escHtml(s) {
  return String(s)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
}
function escAttr(s) {
  return escHtml(s).replace(/"/g, '&quot;');
}
function stripTags(s) {
  return String(s).replace(/<[^>]+>/g, '');
}

function detectGradleVersion(repoRoot) {
  const gradlePath = path.join(repoRoot, 'android/app/build.gradle.kts');
  if (!fs.existsSync(gradlePath)) return '1.5.2';
  const txt = fs.readFileSync(gradlePath, 'utf8');
  const m = /versionName\s*=\s*"([^"]+)"/.exec(txt);
  return m ? m[1].trim().replace(/^v/, '') : '1.5.2';
}

function syncVersionInHtml(html, ver) {
  const cleanVer = ver.replace(/^v/, '');
  const vTag = `v${cleanVer}`;
  return html
    .replace(/https:\/\/github\.com\/waddey\/ko\/releases\/download\/v[0-9.]+\/ko-[0-9.]+-arm64\.apk/g,
      `https://github.com/waddey/ko/releases/download/${vTag}/ko-${cleanVer}-arm64.apk`)
    .replace(/"softwareVersion":\s*"[0-9.]+"/, `"softwareVersion": "${cleanVer}"`)
    .replace(/Download APK \(v[0-9.]+\)/g, `Download APK (${vTag})`)
    .replace(/P1 READY · v[0-9.]+ · ARM64/g, `P1 READY · ${vTag} · ARM64`)
    .replace(/(id="issue-version"[^>]*?value=")v[0-9.]+(")/, `$1${vTag}$2`)
    .replace(/let latestStableTag = 'v[0-9.]+';/, `let latestStableTag = '${vTag}';`);
}

function buildSitemapXml() {
  const pageUrl = code => (code === 'en' ? 'https://waddey.github.io/ko/' : `https://waddey.github.io/ko/${code}/`);
  const alternates = [
    `    <xhtml:link rel="alternate" hreflang="x-default" href="https://waddey.github.io/ko/" />`,
    ...LANGS.map(c => `    <xhtml:link rel="alternate" hreflang="${c}" href="${pageUrl(c)}" />`),
  ].join('\n');

  const urls = LANGS.map(c => [
    '  <url>',
    `    <loc>${pageUrl(c)}</loc>`,
    '    <changefreq>weekly</changefreq>',
    `    <priority>${c === 'en' ? '1.0' : '0.9'}</priority>`,
    alternates,
    '  </url>',
  ].join('\n')).join('\n');

  return `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9"\n        xmlns:xhtml="http://www.w3.org/1999/xhtml">\n${urls}\n</urlset>\n`;
}

function renderLocalizedHtml(baseHtml, lang, dict, cleanVer) {
  const vTag = `v${cleanVer}`;
  const pageUrl = `https://waddey.github.io/ko/${lang}/`;
  let out = baseHtml;

  // 1. Root <html> attributes
  out = out.replace(
    /<html lang="en" data-base="" data-static-lang="en">/,
    `<html lang="${lang}" data-base="../" data-static-lang="${lang}">`
  );

  // 2. Title, description, canonical, Open Graph, Twitter cards
  out = out
    .replace(/<title>[\s\S]*?<\/title>/, `<title>${escHtml(dict.meta_title)}</title>`)
    .replace(/<meta name="description" content="[^"]*" \/>/, `<meta name="description" content="${escAttr(dict.meta_desc)}" />`)
    .replace(/<link rel="canonical" href="https:\/\/waddey\.github\.io\/ko\/" \/>/, `<link rel="canonical" href="${pageUrl}" />`)
    .replace(/<meta property="og:url" content="https:\/\/waddey\.github\.io\/ko\/" \/>/, `<meta property="og:url" content="${pageUrl}" />`)
    .replace(/<meta property="og:title" content="[^"]*" \/>/, `<meta property="og:title" content="${escAttr(dict.meta_title)}" />`)
    .replace(/<meta property="og:description" content="[^"]*" \/>/, `<meta property="og:description" content="${escAttr(dict.meta_desc)}" />`)
    .replace(/<meta property="og:locale" content="en_US" \/>/, `<meta property="og:locale" content="${OG_LOCALE[lang]}" />`)
    .replace(/<meta name="twitter:title" content="[^"]*" \/>/, `<meta name="twitter:title" content="${escAttr(dict.meta_title)}" />`)
    .replace(/<meta name="twitter:description" content="[^"]*" \/>/, `<meta name="twitter:description" content="${escAttr(dict.meta_desc)}" />`);

  // 3. Update JSON-LD blocks (SoftwareApplication + localized FAQPage)
  let ldIndex = 0;
  out = out.replace(/<script type="application\/ld\+json">([\s\S]*?)<\/script>/g, (full, body) => {
    ldIndex++;
    const data = JSON.parse(body);
    if (data['@type'] === 'SoftwareApplication') {
      data.url = pageUrl;
      data.description = dict.meta_desc;
    } else if (data['@type'] === 'FAQPage') {
      data.mainEntity = [1, 2, 3, 4].map(n => ({
        '@type': 'Question',
        name: dict[`faq_q${n}`],
        acceptedAnswer: {
          '@type': 'Answer',
          text: stripTags(dict[`faq_a${n}`]),
        },
      }));
    }
    return `<script type="application/ld+json">\n${JSON.stringify(data, null, 2)}\n  </script>`;
  });

  // 4. Translate [data-i18n="key"] plain text elements
  out = out.replace(/(<([a-zA-Z0-9]+)\b[^>]*?\bdata-i18n="([^"]+)"[^>]*>)([\s\S]*?)(<\/\2>)/g,
    (m, open, tag, key, inner, close) => (dict[key] ? `${open}${escHtml(dict[key])}${close}` : m));

  // 5. Translate [data-i18n-html="key"] rich HTML elements
  out = out.replace(/(<([a-zA-Z0-9]+)\b[^>]*?\bdata-i18n-html="([^"]+)"[^>]*>)([\s\S]*?)(<\/\2>)/g,
    (m, open, tag, key, inner, close) => (dict[key] ? `${open}${dict[key]}${close}` : m));

  // 6. Translate [data-i18n-placeholder="key"] attributes
  out = out.replace(/(\bdata-i18n-placeholder="([^"]+)"\s+placeholder=")[^"]*(")/g,
    (m, pre, key, post) => (dict[key] ? `${pre}${escAttr(dict[key])}${post}` : m));

  // 7. Translate screenshot [data-cap-key="key"] data-cap attributes
  out = out.replace(/(\bdata-cap-key="([^"]+)"[^>]*?\bdata-cap=")[^"]*(")/g,
    (m, pre, key, post) => (dict[key] ? `${pre}${escAttr(dict[key])}${post}` : m));

  // 8. Pre-render initial dynamic labels (badge, download buttons, caption, SFX/CRT/game buttons)
  const badgeTxt = escHtml(dict.hero_badge.replace(/\{ver\}/g, vTag));
  const dlTxt = escHtml(dict.hero_dl.replace(/\{ver\}/g, vTag));
  out = out
    .replace(/(id="version-badge"[\s\S]*?<span>)P1 READY[^<]*(<\/span>)/, `$1${badgeTxt}$2`)
    .replace(/(id="hero-download-label">)[^<]*(<\/span>)/, `$1${dlTxt}$2`)
    .replace(/(id="cta-download"[^>]*>)[^<]*(<\/a>)/, `$1${dlTxt}$2`)
    .replace(/(id="shot-cap">)[^<]*(<\/div>)/, `$1${escHtml(dict.cap_32x)}$2`)
    .replace(/(id="sfx-toggle"[^>]*>)[^<]*(<\/button>)/, `$1${escHtml(dict.sfx_off)}$2`)
    .replace(/(id="btn-crt"[^>]*>)[^<]*(<\/button>)/, `$1${escHtml(dict.crt_off)}$2`)
    .replace(/(id="btn-play-game"[^>]*>)[^<]*(<\/button>)/, `$1${escHtml(dict.hud_play_game)}$2`);

  // 9. Rewrite relative asset links for ../ depth
  out = out
    .replace(/(href|src|data-src)="assets\//g, '$1="../assets/')
    .replace(/href="obtainium-ko\.json"/g, 'href="../obtainium-ko.json"');

  // 10. Seed dynamic strings so initial load needs 0 extra network requests
  const seed = {};
  for (const k of DYNAMIC_KEYS) {
    if (dict[k] !== undefined) seed[k] = dict[k];
  }
  const seedJson = JSON.stringify(seed).replace(/<\//g, '<\\/');
  out = out.replace(/<script>\s*const reducedMotion/, `<script>window.__KO_STATIC_SEED=${seedJson};</script>\n  <script>\n    const reducedMotion`);

  return out;
}

function main() {
  const args = process.argv.slice(2);
  const siteDir = path.resolve(args[0] || 'docs');
  const syncOnly = args.includes('--sync-only');
  const verIdx = args.indexOf('--version');
  const repoRoot = path.resolve(__dirname, '..');
  const rawVer = (verIdx !== -1 && args[verIdx + 1]) ? args[verIdx + 1] : detectGradleVersion(repoRoot);
  const cleanVer = rawVer.trim().replace(/^v/, '');

  const indexPath = path.join(siteDir, 'index.html');
  let baseHtml = fs.readFileSync(indexPath, 'utf8');
  baseHtml = syncVersionInHtml(baseHtml, cleanVer);
  fs.writeFileSync(indexPath, baseHtml, 'utf8');
  fs.writeFileSync(path.join(siteDir, 'sitemap.xml'), buildSitemapXml(), 'utf8');
  console.log(`Synced ${indexPath} and sitemap.xml to v${cleanVer}`);

  if (syncOnly) return;

  for (const lang of LANGS) {
    if (lang === 'en') continue;
    const dictPath = path.join(siteDir, 'locales', `${lang}.json`);
    const dict = JSON.parse(fs.readFileSync(dictPath, 'utf8'));
    const langDir = path.join(siteDir, lang);
    fs.mkdirSync(langDir, { recursive: true });
    const localizedHtml = renderLocalizedHtml(baseHtml, lang, dict, cleanVer);
    fs.writeFileSync(path.join(langDir, 'index.html'), localizedHtml, 'utf8');
    console.log(`Generated ${path.join(lang, 'index.html')} (${Buffer.byteLength(localizedHtml)} bytes)`);
  }
}

main();
