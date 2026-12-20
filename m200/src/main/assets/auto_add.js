// Portal Motorline (Flutter): porneste accesibilitatea, apasa "+ Add", completeaza Numar si Nume.
// Primeste window.__u = {nume, tel}. Raspunde prin AndroidDl.report(text).
(function () {
  var u = window.__u || {};
  function rep(t) { try { AndroidDl.report(t); } catch (e) {} }
  function txt(el) { return ((el.getAttribute && (el.getAttribute('aria-label') || '')) + ' ' + (el.textContent || '')).replace(/\s+/g, ' ').trim(); }
  function enableA11y() {
    var ph = document.querySelector('flt-semantics-placeholder') ||
      Array.prototype.slice.call(document.querySelectorAll('[aria-label]')).filter(function (e) { return /enable accessibility/i.test(e.getAttribute('aria-label')); })[0];
    if (ph) { try { ph.click(); } catch (e) {} ph.dispatchEvent(new Event('click', { bubbles: true })); }
  }
  function nodes() { return Array.prototype.slice.call(document.querySelectorAll('flt-semantics, [role], input, textarea, button')); }
  function tap(el) {
    var r = el.getBoundingClientRect(), x = r.left + r.width / 2, y = r.top + r.height / 2;
    ['pointerdown', 'mousedown', 'pointerup', 'mouseup', 'click'].forEach(function (t) {
      var E = t.indexOf('pointer') === 0 ? PointerEvent : MouseEvent;
      el.dispatchEvent(new E(t, { bubbles: true, cancelable: true, clientX: x, clientY: y, pointerId: 1, pointerType: 'touch', isPrimary: true }));
    });
  }
  function findAdd() {
    return nodes().filter(function (e) { var t = txt(e); return /^(\+\s*)?(add|adicionar|adauga)$/i.test(t) || /^(\+\s*)?add user$/i.test(t); })
      .sort(function (a, b) { return txt(a).length - txt(b).length; })[0];
  }
  function fields() { return Array.prototype.slice.call(document.querySelectorAll('input, textarea')).filter(function (i) { return i.type !== 'hidden'; }); }
  function label(i) {
    var l = (i.getAttribute('aria-label') || '') + ' ' + (i.placeholder || '') + ' ' + (i.name || '');
    var p = i.closest('flt-semantics'); if (p && !l.trim()) l = txt(p);
    return l.trim();
  }
  function setVal(i, v) {
    i.focus();
    var proto = i.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
    Object.getOwnPropertyDescriptor(proto, 'value').set.call(i, v);
    try { i.setSelectionRange(v.length, v.length); } catch (e) {}
    i.dispatchEvent(new InputEvent('input', { bubbles: true, data: v, inputType: 'insertText' }));
    i.dispatchEvent(new Event('change', { bubbles: true }));
  }
  function fill(tries) {
    var fs = fields();
    var nr = fs.filter(function (i) { return /numb|num[eă]r|phone|telef|tlm|mobile|credential/i.test(label(i)); })[0];
    var nm = fs.filter(function (i) { return /name|nume|nome/i.test(label(i)) && !/numb|num[eă]r/i.test(label(i)); })[0];
    if (!nr && !nm && tries > 0) { setTimeout(function () { fill(tries - 1); }, 600); return; }
    var done = [];
    if (nr && u.tel) { setVal(nr, u.tel); done.push('numar'); }
    if (nm && u.nume) { setVal(nm, u.nume); done.push('nume'); }
    rep(done.length ? 'Completat: ' + done.join(', ') + '. Verifica si apasa Save.' :
      'Am deschis Add, dar nu am gasit campurile. Campuri vazute: ' + fs.map(label).join(' | '));
  }
  enableA11y();
  setTimeout(function () {
    var add = findAdd();
    if (!add) {
      // poate formularul e deja deschis
      if (fields().length) { fill(3); return; }
      var vazute = nodes().map(txt).filter(function (t) { return t && t.length < 30; }).slice(0, 25);
      rep('Nu am gasit butonul Add. Butoane vazute: ' + vazute.join(' | '));
      return;
    }
    tap(add);
    setTimeout(function () { fill(5); }, 1200);
  }, 900);
  return 'start';
})();
