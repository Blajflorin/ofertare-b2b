# Ofertare B2B – aplicatie Android

Aplicatia are doua taburi:

- **B2B Telesystem**: platforma b2b.telesystem.ro deschisa direct in aplicatie. Te loghezi o data, iar sesiunea ramane salvata pe telefon.
- **Oferta**: produse, adaos, manopera, TVA si oferta in PDF, cu datele firmei tale.

## Cum folosesti aplicatia

1. In tabul **B2B**, cauti produsul.
2. **Selectezi cu degetul** textul produsului: denumirea, codul si pretul.
3. Apesi butonul rosu **„+ In oferta”**. Aplicatia completeaza singura denumirea, codul si pretul din textul selectat. Verifici datele si apesi **Adauga**.
4. In tabul **Oferta** pui clientul, adaosul si manopera, apoi apesi **PDF / Print**, apoi **Salvare ca PDF**.

Setarile firmei (nume, CUI, adresa, adaos implicit, TVA) le completezi o singura data, la **Setari firma**.

## Cum obtii APK-ul fara Android Studio (cu GitHub)

1. Iti faci un cont gratuit pe github.com.
2. Creezi un repository nou, de exemplu `ofertare-b2b`. Poate fi privat.
3. Apesi **Add file → Upload files** si urci tot continutul arhivei: folderele `app`, `.github` si fisierele de langa ele.
   Folderul `.github` este ascuns in unele telefoane si poate lipsi la urcare. Daca nu apare, il creezi direct pe GitHub: **Add file → Create new file**, cu numele `.github/workflows/build.yml`, si copiezi in el continutul fisierului din arhiva.
4. Deschizi tabul **Actions**. Compilarea porneste singura si dureaza cam 5–8 minute.
5. Cand apare bifa verde, intri in compilare. La **Artifacts** descarci `OfertareB2B-apk`, dezarhivezi si instalezi `app-debug.apk` pe telefon. Telefonul iti cere sa permiti instalarea din surse necunoscute.

## Cu Android Studio

Deschizi folderul `OfertareB2B` si apesi **Run**. Gradle 8.9, Android Gradle Plugin 8.5.2, JDK 17.

## De stiut

- Daca platforma Telesystem nu se incarca in aplicatie (pagina alba), iti scriu varianta in care b2b se deschide intr-un tab Chrome din aplicatie.
- Pretul preluat automat este ultimul numar urmat de „lei” din textul selectat. Verifica-l inainte sa apesi Adauga, pentru ca pe pagina pot aparea mai multe preturi (cu TVA sau fara, de lista sau de partener).
- Aplicatia calculeaza adaosul la pretul de achizitie **fara TVA**, iar pe oferta pune preturile cu TVA.
