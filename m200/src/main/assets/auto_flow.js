// Drumul complet in Portal Motorline (Flutter):
// [Devices] -> dispozitivul (window.__dev, ex. "turnului") -> Users -> + Add -> completeaza numarul (si numele).
// window.__u = {nume, tel}. Raporteaza prin AndroidDl.report(text).
(function () {
  var u = window.__u || {}, dev = (window.__dev || 'turnului').toLowerCase();
  function rep(t) { try { AndroidDl.report(t); } catch (e) {} }
  function txt(el) { return ((el.getAttribute && (el.getAttribute('aria-label') || '')) + ' ' + (el.textContent || '')).replace(/\s+/g, ' ').trim(); }
  function vis(el) { var r = el.getBoundingClientRect(); return r.width > 2 && r.height > 2 && r.bottom > 0 && r.top < innerHeight; }
  function enableA11y() {
    var ph = document.querySelector('flt-semantics-placeholder') ||
      Array.prototype.slice.call(document.querySelectorAll('[aria-label]')).filter(function (e) { return /enable accessibility/i.test(e.getAttribute('aria-label')); })[0];
    if (ph) { try { ph.click(); } catch (e) {} }
  }
  function all() { return Array.prototype.slice.call(document.querySelectorAll('flt-semantics, [role], button, a')).filter(vis); }
  function find(re) {
    return all().filter(function (e) { return re.test(txt(e)); })
      .sort(function (a, b) { return txt(a).length - txt(b).length; })[0];
  }
  function tap(el) {
    var r = el.getBoundingClientRect(), x = r.left + r.width / 2, y = r.top + r.height / 2;
    ['pointerdown', 'mousedown', 'pointerup', 'mouseup', 'click'].forEach(function (t) {
      var E = t.indexOf('pointer') === 0 ? PointerEvent : MouseEvent;
      el.dispatchEvent(new E(t, { bubbles: true, cancelable: true, clientX: x, clientY: y, pointerId: 1, pointerType: 'touch', isPrimary: true, button: 0 }));
    });
  }
  function inputs() { return Array.prototype.slice.call(document.querySelectorAll('input, textarea')).filter(function (i) { return i.type !== 'hidden' && vis(i); }); }
  function lab(i) { var l = (i.getAttribute('aria-label') || '') + ' ' + (i.placeholder || ''); var p = i.closest('flt-semantics'); if (!l.trim() && p) l = txt(p); return l.trim(); }
  function setVal(i, v) {
    i.focus();
    var proto = i.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
    Object.getOwnPropertyDescriptor(proto, 'value').set.call(i, v);
    try { i.setSelectionRange(v.length, v.length); } catch (e) {}
    i.dispatchEvent(new InputEvent('input', { bubbles: true, data: v, inputType: 'insertText' }));
    i.dispatchEvent(new Event('change', { bubbles: true }));
  }
  function formOpen() { return !!(find(/^add user$/i) || find(/^save$/i)); }
  // numarul fara prefix: portalul are deja +40 in fata
  function local(t) { t = String(t || '').replace(/[^\d+]/g, ''); return t.replace(/^\+?40/, '').replace(/^0040/, '').replace(/^0/, ''); }
  // campul din dreapta etichetei (ex. "Number"): elementul editabil sau cel mai din dreapta cu acel text
  function field(re) {
    var c = Array.prototype.slice.call(document.querySelectorAll('input, textarea, [role="textbox"], flt-semantics')).filter(vis)
      .filter(function (e) { return re.test(txt(e) + ' ' + (e.placeholder || '')); });
    var ed = c.filter(function (e) { return /INPUT|TEXTAREA/.test(e.tagName) || e.getAttribute('role') === 'textbox'; });
    var list = ed.length ? ed : c;
    return list.sort(function (a, b) { return b.getBoundingClientRect().left - a.getBoundingClientRect().left; })[0];
  }
  function editor() {
    var a = document.activeElement;
    if (a && /INPUT|TEXTAREA/.test(a.tagName)) return a;
    var h = document.querySelectorAll('flt-text-editing-host input, flt-text-editing-host textarea, input, textarea');
    return h.length ? h[h.length - 1] : null;
  }
  function typeInto(re, val, done) {
    var f = field(re);
    if (!f) return done(false, 'nu am gasit campul');
    if (/INPUT|TEXTAREA/.test(f.tagName)) { f.focus(); } else { tap(f); }
    setTimeout(function () {
      var e = /INPUT|TEXTAREA/.test(f.tagName) ? f : editor();
      if (e) e.focus();
      // tastare reala din Android (merge sigur in Flutter); daca nu e disponibila, setam valoarea direct
      var tastat = false;
      try { AndroidDl.typeKeys(val); tastat = true; } catch (x) {}
      if (!tastat) { if (!e) return done(false, 'campul nu s-a activat'); setVal(e, val); }
      setTimeout(function () { done(true); }, 400 + val.length * 60);
    }, 500);
  }
  function fill() {
    var nr = local(u.tel);
    typeInto(/^\s*number\s*$|^numero$/i, nr, function (ok1, why1) {
      var next = function (ok2) {
        rep(ok1 ? 'Am pus numarul ' + nr + (ok2 ? ' si numele' : '') + '. Verifica si apasa SAVE.'
                : 'Am deschis Add User, dar numarul nu s-a pus (' + why1 + '). Campuri vazute: ' +
                  Array.prototype.slice.call(document.querySelectorAll('input, textarea, [role="textbox"]')).map(function (i) { return i.tagName + ':' + (i.getAttribute('aria-label') || i.placeholder || ''); }).join(' | '));
      };
      if (u.nume) typeInto(/^\s*name\s*$|^nome$/i, u.nume, function (ok2) { next(ok2); }); else next(false);
    });
  }
  var pas = 0, istoric = [];
  function step() {
    pas++;
    if (pas > 12) { rep('M-am oprit. Pasi: ' + istoric.join(' > ') + '. Am vazut: ' + all().map(txt).filter(function (t) { return t && t.length < 25; }).slice(0, 20).join(' | ')); return; }
    if (formOpen()) { fill(); return; }
    var add = find(/^(\+\s*)?(add|add user|adicionar)$/i);
    if (add && istoric.filter(function (x) { return x === 'Add'; }).length < 2) { istoric.push('Add'); tap(add); return setTimeout(step, 1300); }
    var d = all().filter(function (e) { return txt(e).toLowerCase().indexOf(dev) >= 0 && txt(e).length < 60; })
      .sort(function (a, b) { return txt(a).length - txt(b).length; })[0];
    if (d && istoric.indexOf('dispozitiv') < 0) { istoric.push('dispozitiv'); tap(d); return setTimeout(step, 1500); }
    var users = find(/^users?$|^utilizadores$/i);
    if (users && istoric.indexOf('Users') < 0 && (istoric.indexOf('dispozitiv') >= 0 || !d)) { istoric.push('Users'); tap(users); return setTimeout(step, 1300); }
    var devs = find(/^(devices|dispositivos|my devices)$/i);
    if (devs && istoric.indexOf('Devices') < 0) { istoric.push('Devices'); tap(devs); return setTimeout(step, 1500); }
    setTimeout(step, 900);
  }
  enableA11y();
  setTimeout(step, 1000);
  return 'start';
})();
