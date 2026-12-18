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
  var r = { denumire: '', cod: '', descriere: '', pretFaraTva: 0, pretSursa: '', selectie: sel };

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

  // 5. Pretul fara TVA: cautam toate preturile si contextul din jurul lor
  var text = sel || body;
  var re = /(\d{1,3}(?:[.\s]\d{3})*(?:,\d{1,2})|\d+(?:[.,]\d{1,2})?)\s*(?:lei|ron)\b/ig;
  var c, best = null, cuTva = null, first = null;
  while ((c = re.exec(text)) !== null) {
    var ctx = text.slice(Math.max(0, c.index - 60), c.index + c[0].length + 25).toLowerCase();
    var v = num(c[1]); if (!v) continue;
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
