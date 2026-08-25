# Evently Stripe sandbox bez Blaze plana

Ovaj režim je namenjen lokalnoj demonstraciji na Android emulatoru. Stripe koristi sandbox, Firebase Functions rade na računaru, a nijedna prava kartica niti pravi novac nisu uključeni.

## Jednokratno podešavanje

### 1. Lokalni Stripe ključevi

U folderu `functions` kopiraj primer:

```powershell
Copy-Item functions\.secret.local.example functions\.secret.local
```

Otvori `functions\.secret.local` i zameni vrednosti:

```text
STRIPE_SECRET_KEY=sk_test_tvoj_ceo_kljuc
STRIPE_PUBLISHABLE_KEY=pk_test_tvoj_ceo_kljuc
STRIPE_WEBHOOK_SECRET=whsec_local_demo_not_used
```

`.secret.local` je ignorisan u Gitu. Ne šalji ga i ne koristi `sk_live_`/`pk_live_` ključeve.

### 2. Firebase prijava i pravila

Iz korena projekta:

```powershell
firebase login
firebase use evently-871ed
firebase deploy --only firestore:rules
```

Deploy samo Firestore pravila ne zahteva Blaze plan. Cloud Functions se ne deploy-uju.

## Svaki put pre pokretanja aplikacije

U terminalu, iz korena projekta, pokreni:

```powershell
firebase emulators:start --only functions
```

Terminal mora ostati otvoren dok testiraš plaćanje. Kada se pojavi poruka da je Functions emulator pokrenut na portu `5001`, pokreni debug aplikaciju na Android emulatoru.

## Test kupovina

Za uspeh koristi:

- kartica `4242 4242 4242 4242`
- datum `12/34`
- CVC `123`
- ostala polja proizvoljno

Za odbijenu test uplatu koristi `4000 0000 0000 9995`.

Posle uspeha Stripe sandbox potvrđuje PaymentIntent, a Evently dodaje kartu u postojeći Firestore i prikazuje je u „Moje karte“.

## Važna ograničenja lokalnog demo režima

- Računar i Functions emulator moraju biti uključeni.
- Predviđeno je testiranje na Android emulatoru (`10.0.2.2` predstavlja računar).
- Lokalni režim je za demonstraciju, ne za produkciju.
- Za produkciju se koristi serverska finalizacija i zaključana Firestore pravila, što zahteva hostovan backend.
