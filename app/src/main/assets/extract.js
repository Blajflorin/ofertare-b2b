// Ruleaza pe pagina B2B Telesystem si intoarce datele produsului deschis.
// Rezultat: { denumire, cod, descriere, pretFaraTva, pretSursa, selectie }
(function () {
  function clean(t) { return (t || '').replace(/\s+/g, ' ').trim(); }
  function num(s) {
    s = String(s).replace(/\s/g, '').replace(/lei|ron/ig, '');
    if (s.indexOf(',') >= 0 && s.indexOf('.') >= 0) s = s.replace(/\./g, '').replace(',', '.');
    else if (s.indexOf(',') >= 0) s = s.replace(',', '.');
    var v = parseFloat(s); return isNaN(v) ? 0 : v;
  }
  var sel = clean((window.getSelection() || '').toString());
  var r = { denumire: '', cod: '', descriere: '', pretFaraTva: 0, pretSursa: '', selectie: sel, poza: '' };

  // Poza produsului: imaginea afisata cel mai mare pe ecran (nu iconite / logo), micsorata la 160px
  try {
    var best = null, bestA = 0;
    document.querySelectorAll('img').forEach(function (im) {
      var src = im.currentSrc || im.src || '';
      if (!src || /logo|icon|avatar|banner|flag|sprite|placeholder|no[-_]?image|\.svg/i.test(src)) return;
      if (im.closest && im.closest('header, nav, footer')) return;
      var rc = im.getBoundingClientRect(), w = rc.width, h = rc.height, a = w * h;
      if ((im.naturalWidth || 0) < 120 || w < 60 || h < 60) return;
      if (a > bestA) { best = im; bestA = a; }
    });
    var og = (document.querySelector('meta[property="og:image"]') || {}).content || '';
    if (best) {
      try {
        var k = 160 / Math.max(best.naturalWidth, best.naturalHeight);
        var cv = document.createElement('canvas'); cv.width = Math.round(best.naturalWidth * k); cv.height = Math.round(best.naturalHeight * k);
        var cx = cv.getContext('2d'); cx.fillStyle = '#fff'; cx.fillRect(0, 0, cv.width, cv.height);
        cx.drawImage(best, 0, 0, cv.width, cv.height);
        r.poza = cv.toDataURL('image/jpeg', 0.8);
      } catch (e) { r.poza = best.currentSrc || best.src; }
    } else if (og && !/logo/i.test(og)) r.poza = og;
  } catch (e) {}

  // 1. Date structurate (JSON-LD Product), daca pagina le are
  try {
    document.querySelectorAll('script[type="application/ld+json"]').forEach(function (s) {
      var d = JSON.parse(s.textContent); var arr = Array.isArray(d) ? d : [d];
      arr.forEach(function (o) {
        if (o && /Product/i.test(o['@type'])) {
          r.denumire = r.denumire || clean(o.name);
          r.cod = r.cod || clean(o.sku || o.mpn || '');
          r.descriere = r.descriere || clean(o.description || '');
        }
      });
    });
  } catch (e) {}

  // 2. Denumirea: titlul principal al paginii
  if (!r.denumire) {
    var h = document.querySelector('h1') || document.querySelector('h2');
    r.denumire = clean(h ? (h.innerText || h.textContent) : '') ||
      clean((document.querySelector('meta[property="og:title"]') || {}).content) || clean(document.title);
  }

  var body = document.body ? (document.body.innerText || document.body.textContent || '') : '';

  // 3. Codul produsului
  if (!r.cod) {
    var m = body.match(/[Cc]od(?:\s*[Pp]rodus|\s*[Aa]rticol)?\s*[:#]?\s*([A-Z0-9][A-Z0-9\-./_]{2,})/);
    if (m) r.cod = m[1];
  }

  // 4. Descrierea: blocul de descriere sau meta description, scurtat
  if (!r.descriere) {
    var dEl = document.querySelector('[class*="descri" i], [id*="descri" i], [class*="specif" i]');
    var dTxt = dEl ? clean(dEl.innerText || dEl.textContent) : '';
    if (!dTxt) dTxt = clean((document.querySelector('meta[name="description"]') || {}).content);
    r.descriere = dTxt;
  }
  r.descriere = r.descriere.replace(/^descriere\s*:?\s*/i, '');
  if (r.descriere.length > 220) r.descriere = r.descriere.slice(0, 220).replace(/\s+\S*$/, '') + '…';

  // 5a. Telesystem: "Pretul tau: 679 ^25 Lei" (zecimalele sunt intr-un element separat)
  function pretDupaEticheta(reEticheta) {
    var w = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null), n, gasit = false, tok = [];
    while ((n = w.nextNode())) {
      var t = (n.nodeValue || '').trim(); if (!t) continue;
      if (!gasit) { if (reEticheta.test(t)) { gasit = true; var rest = t.replace(reEticheta, '').replace(/^[\s:]+/, ''); if (!rest) continue; t = rest; } else continue; }
      var parts = t.match(/[\d.,]+|lei/ig) || [];
      for (var i = 0; i < parts.length; i++) {
        if (/lei/i.test(parts[i])) { i = 99; break; }
        tok.push(parts[i]);
      }
      if (i >= 99 || tok.length >= 2 || /lei/i.test(t)) break;
      if (tok.length === 0 && t.length > 40) return 0;
    }
    if (!tok.length) return 0;
    var intreg = tok[0], zec = tok[1];
    if (/[,]\d{1,2}$/.test(intreg) || (!zec && /\.\d{2}$/.test(intreg) && !/\.\d{3}/.test(intreg))) return num(intreg);
    intreg = intreg.replace(/[.,]/g, '');
    return parseFloat(intreg + (zec && /^\d{1,2}$/.test(zec) ? '.' + zec : '')) || 0;
  }
  // Curatare denumire si descriere
  var mc = r.denumire.match(/\s*[-–]?\s*Cod\s*produs\s*:?\s*([A-Z0-9][A-Z0-9\-./_]+)/i);
  if (mc) { r.cod = mc[1]; r.denumire = r.denumire.slice(0, mc.index).trim(); }
  r.denumire = r.denumire.replace(/\s*[-–]\s*$/, '');
  var brand = (r.denumire.match(/\s[-–]\s([^-–]+)$/) || [])[1];
  if (brand) r.descriere = r.descriere.replace(new RegExp('^(model\\s*\\/\\s*)?produc[aă]tor\\s*' + brand.trim().replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '(\\s*\\([^)]*\\))?\\s*', 'i'), '');
  r.descriere = r.descriere.replace(/^(model\s*\/\s*)?produc[aă]tor\s*\S+(\s*\([^)]*\))?\s*/i, '');
  var faraTvaPagina = /nu\s+includ\s+tva|f[aă]r[aă]\s+tva/i.test(body);
  var pt = 0;
  try { pt = pretDupaEticheta(/pre[tț](ul)?\s+(special\s+pentru\s+tine|t[aă]u|promo[tț]ional|redus)\s*:?/i) || pretDupaEticheta(/pre[tț]\s*(partener|net|achizi[tț]ie)\s*:?/i); } catch (e) {}
  if (pt && !sel) {
    var tv = body.match(/\+\s*([\d.,]+)\s*lei\s*\(?\s*timbru\s+verde/i), tvv = tv ? num(tv[1]) : 0;
    r.pretFaraTva = Math.round((pt + tvv) * 100) / 100;
    r.pretSursa = (faraTvaPagina ? 'pretul tau, fara TVA' : 'pretul tau – verifica TVA') + (tvv ? ' + ' + tvv.toFixed(2).replace('.', ',') + ' timbru verde' : '');
    return JSON.stringify(r);
  }

  // 5b. Preturi afisate ca "349 <sup>00</sup> lei" (Spy Shop si altele): citim din elemente
  function preturiDom() {
    var out = [];
    document.querySelectorAll('sup').forEach(function (sp) {
      var el = sp.parentElement; if (!el) return;
      if (el.closest('li, header, footer, nav, [class*="related" i], [class*="upsell" i], [class*="crosssell" i], [class*="slider" i], [class*="carousel" i]')) return;
      var full = clean(el.textContent);
      var m = full.match(/^([\d.\s]+?)\s*(\d{1,2})\s*(lei|ron)$/i);
      var zec = clean(sp.textContent);
      if (!m || !/^\d{1,2}$/.test(zec)) return;
      var intreg = full.slice(0, full.indexOf(zec) >= 0 ? full.lastIndexOf(zec, full.search(/lei|ron/i)) : 0).replace(/[^\d]/g, '');
      if (!intreg) return;
      var v = parseFloat(intreg + '.' + (zec.length === 1 ? zec + '0' : zec));
      var cs = window.getComputedStyle ? getComputedStyle(el) : null;
      var taiat = /line-through/.test((cs && cs.textDecorationLine) || '') || !!el.closest('del, s, [class*="old" i]');
      var ctxEl = el.parentElement && el.parentElement.parentElement ? el.parentElement.parentElement : el;
      var ctx = clean(ctxEl.textContent).toLowerCase();
      out.push({ v: v, taiat: taiat, ctx: ctx });
    });
    return out;
  }
  var pd = [];
  try { pd = preturiDom().filter(function (x) { return !x.taiat && x.v > 0; }); } catch (e) {}
  if (pd.length && !sel) {
    // doua preturi unde unul = celalalt + 21% TVA: cel mic e fara TVA (ex. 255,37 si 309,00)
    var pereche = null;
    pd.forEach(function (a) { pd.forEach(function (b) {
      if (!pereche && b.v > a.v && Math.abs(a.v * 1.21 - b.v) <= 1) pereche = { fara: a.v, cu: b.v };
    }); });
    if (pereche && !sel) {
      r.pretFaraTva = pereche.fara;
      r.pretSursa = 'pret fara TVA (cu TVA: ' + pereche.cu.toFixed(2).replace('.', ',') + ')';
      return JSON.stringify(r);
    }
    // Spy Shop logat ca partener: pretul tau (cel mai mic) e fara TVA; un singur pret = pret public cu TVA
    var distincte = pd.map(function (x) { return x.v; }).filter(function (v, i, a) { return a.indexOf(v) === i; });
    if (/spy-shop/i.test(location.host) && distincte.length >= 2 && !sel) {
      r.pretFaraTva = Math.min.apply(null, distincte);
      r.pretSursa = 'pretul tau de partener (presupus fara TVA – verifica)';
      return JSON.stringify(r);
    }
    var marcat = pd.filter(function (x) { return /f[aă]r[aă]\s*tva|pre[tț]\s*(partener|net|t[aă]u)|special/.test(x.ctx); })[0];
    var ales = marcat || pd.reduce(function (a, b) { return b.v < a.v ? b : a; });
    var fara = (marcat && /f[aă]r[aă]\s*tva/.test(marcat.ctx)) || faraTvaPagina;
    var cu = /cu\s*tva|tva\s*inclus/.test(ales.ctx);
    if (fara && !cu) { r.pretFaraTva = ales.v; r.pretSursa = 'pret fara TVA'; }
    else { r.pretFaraTva = Math.round(ales.v / 1.21 * 100) / 100; r.pretSursa = 'pagina arata ' + ales.v.toFixed(2).replace('.', ',') + ' cu TVA, am scazut TVA – verifica'; }
    return JSON.stringify(r);
  }

  // 5c. Varianta generala: cautam toate preturile si contextul din jurul lor
  var text = sel || body;
  var re = /(\d{1,3}(?:[.\s]\d{3})*(?:,\d{1,2})|\d+(?:[.,]\d{1,2})?)\s*(?:lei|ron)\b/ig;
  var c, best = null, cuTva = null, first = null;
  while ((c = re.exec(text)) !== null) {
    var ctx = text.slice(Math.max(0, c.index - 60), c.index + c[0].length + 25).toLowerCase();
    var v = num(c[1]); if (!v) continue;
    if (/transport|comenzil|mai\s+mare\s+de|minim|timbru|prp/.test(ctx)) continue;
    if (!first) first = v;
    if (/f[aă]r[aă]\s*tva|pre[tț]\s*(partener|net|achizi)|\bnet\b/.test(ctx)) { if (!best) best = v; }
    else if (/cu\s*tva|tva\s*inclus|incl/.test(ctx)) { if (!cuTva) cuTva = v; }
  }
  if (best) { r.pretFaraTva = best; r.pretSursa = 'fara TVA'; }
  else if (cuTva) { r.pretFaraTva = Math.round(cuTva / 1.21 * 100) / 100; r.pretSursa = 'calculat din pret cu TVA'; }
  else if (first) { r.pretFaraTva = first; r.pretSursa = 'nu scrie daca e cu/fara TVA – verifica'; }

  // Daca s-a selectat text, denumirea vine din selectie
  if (sel && sel.length < 200) r.denumire = sel.split(/ (?=\d+[.,]?\d*\s*lei)/i)[0];
  return JSON.stringify(r);
})();
