// Cauta window.__q in casuta de cautare a site-ului deschis (Telesystem B2B sau alt furnizor).
(function () {
  var q = window.__q || '';
  function visible(el) { var r = el.getBoundingClientRect(); return r.width > 0 && r.height > 0 && getComputedStyle(el).visibility !== 'hidden'; }
  function findInput() {
    var all = Array.prototype.slice.call(document.querySelectorAll('input[type="search"], input[type="text"], input:not([type])'));
    var good = all.filter(function (i) {
      var t = ((i.placeholder || '') + ' ' + (i.name || '') + ' ' + (i.id || '') + ' ' + (i.className || '') + ' ' + (i.getAttribute('aria-label') || '')).toLowerCase();
      return /caut|search|query|\bq\b|keyword/.test(t) || i.type === 'search';
    });
    return good.filter(visible)[0] || good[0] || null;
  }
  function setVal(i, v) {
    var setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;
    setter.call(i, v);
    i.dispatchEvent(new Event('input', { bubbles: true }));
    i.dispatchEvent(new Event('change', { bubbles: true }));
  }
  function submit(i) {
    i.focus();
    ['keydown', 'keypress', 'keyup'].forEach(function (t) {
      i.dispatchEvent(new KeyboardEvent(t, { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true }));
    });
    setTimeout(function () {
      if (i.form) { try { i.form.requestSubmit ? i.form.requestSubmit() : i.form.submit(); } catch (e) { i.form.submit(); } }
      else {
        var b = (i.parentElement && i.parentElement.querySelector('button, [type="submit"]')) ||
                document.querySelector('button[type="submit"], [class*="search" i] button');
        if (b) b.click();
      }
    }, 300);
  }
  var inp = findInput();
  if (inp && visible(inp)) { setVal(inp, q); submit(inp); return 'ok'; }
  // casuta ascunsa: apasam iconita de cautare si incercam din nou
  var btn = Array.prototype.slice.call(document.querySelectorAll('button, a, [role="button"], [class*="search" i], [class*="cauta" i]'))
    .filter(function (b) { var t = ((b.getAttribute('aria-label') || '') + ' ' + (b.title || '') + ' ' + (b.className || '') + ' ' + (b.textContent || '')).toLowerCase(); return /caut|search|magnif|lupa/.test(t) && visible(b); })[0];
  if (btn) btn.click();
  setTimeout(function () { var i2 = findInput(); if (i2) { setVal(i2, q); submit(i2); } }, 700);
  return inp || btn ? 'ok' : 'nu';
})();
