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
  function formOpen() {
    return inputs().some(function (i) { return /numb|num[eă]r|phone|telef|mobile/i.test(lab(i)); });
  }
  function fill() {
    var fs = inputs();
    var nr = fs.filter(function (i) { return /numb|num[eă]r|phone|telef|mobile/i.test(lab(i)); })[0];
    var nm = fs.filter(function (i) { return /name|nume|nome/i.test(lab(i)) && !/numb|num[eă]r/i.test(lab(i)); })[0];
    var d = [];
    if (nr && u.tel) { setVal(nr, u.tel); d.push('numarul ' + u.tel); }
    if (nm && u.nume) { setVal(nm, u.nume); d.push('numele'); }
    rep(d.length ? 'Gata: am pus ' + d.join(' si ') + '. Verifica si apasa Save.' : 'Formular deschis, dar nu am gasit campul de numar. Campuri: ' + fs.map(lab).join(' | '));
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
