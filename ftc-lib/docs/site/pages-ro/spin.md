# Backspin și topspin
> O roată nu doar împinge mingea, ci o și rotește. Partea pe care se află roata hotărăște în ce sens.

<svg viewBox="0 0 490 230" role="img" aria-label="Backspin și topspin: roata este sub minge sau deasupra ei." style="width:100%;height:auto;max-width:560px;display:block;margin:20px 0" fill="none" stroke="currentColor" stroke-width="3" font-size="18"><circle cx="95" cy="125" r="22" fill="#fd0" stroke="none"/><circle cx="95" cy="185" r="38"/><path d="M45 101H145"/><path d="M79 161L111 161M101 155L111 161L101 167"/><path d="M129 125L185 125M175 119L185 125L175 131"/><path d="M232 137L232 103M226 113L232 103L238 113"/><circle cx="205" cy="125" r="16" fill="#fd0" stroke="none"/><g fill="currentColor" stroke="none"><text x="4" y="20" font-weight="700">Backspin</text><text x="73" y="198">roată</text><text x="152" y="106">hood</text></g><circle cx="345" cy="125" r="22" fill="#fd0" stroke="none"/><circle cx="345" cy="65" r="38"/><path d="M295 149H395"/><path d="M329 89L361 89M351 83L361 89L351 95"/><path d="M379 125L435 125M425 119L435 125L425 131"/><path d="M482 113L482 147M488 137L482 147L476 137"/><circle cx="455" cy="125" r="16" fill="#fd0" stroke="none"/><g fill="currentColor" stroke="none"><text x="254" y="20" font-weight="700">Topspin</text><text x="323" y="62">roată</text><text x="402" y="154">hood</text></g></svg>

## Două feluri de lansator

| Unde este roata | Rotire | În aer |
|---|---|---|
| sub minge, cu hood-ul deasupra | backspin | aerul ridică puțin mingea, deci zboară mai mult |
| deasupra mingii, cu hood-ul dedesubt | topspin | aerul împinge mingea în jos, deci are nevoie de puțin mai multă viteză |

Unele echipe îi spun celui de-al doilea undershooter, pentru că mingea trece pe sub roată.

## Cât de tare se rotește

Mingea atinge două suprafețe. Viteza ei este media lor, iar diferența o face să se rotească:

- **viteza** = (roata + cealaltă parte) ÷ 2
- **rotirea** = (roata − cealaltă parte) ÷ (roata + cealaltă parte)

| Cealaltă parte | Rotire |
|---|---|
| un hood care stă pe loc | până la 100%, iar mingea zboară cu jumătate din viteza suprafeței roții |
| o a doua roată, de două ori mai lentă | cam 33% |
| o a doua roată, la fel de rapidă | deloc |

La 100% suprafața mingii se rotește la fel de repede cum zboară mingea. O minge reală alunecă și este strânsă, deci așteaptă-te la mai puțin.

Cu două motoare le poți alege pe amândouă, viteza și rotirea:

@code spinwheels

## Care este mai bun

[Simulatorul](tools) dă aceste numere pentru o aruncare de la 2 m în stup (Hive), lansată la 57,5° de la 35 cm deasupra podelei:

| | Viteza de lansare | Timpul de zbor | Cade în deschidere la | Între 3% prea încet și 3% prea repede |
|---|---|---|---|---|
| 100% backspin | 6,08 m/s | 0,70 s | 33° | 27 cm diferență de înălțime |
| Fără rotire | 6,14 m/s | 0,66 s | 28° | 24 cm |
| 100% topspin | 6,25 m/s | 0,61 s | 23° | 21 cm |

- **Backspin** coboară mai abrupt, ceea ce ajută la o deschidere îndreptată în sus.
- **Topspin** ajunge mai repede și iartă puțin mai bine o viteză greșită a roții. Ajunge mai plat, deci aproape de țintă poate lovi marginea de jos.

Diferența este mică. O viteză constantă a roții și un hood care nu se mișcă contează mai mult decât felul rotirii. Alege lansatorul care este mai ușor de construit și de alimentat pe robotul tău.

:::warn
Aceste numere sunt calculate, nu măsurate. Greutatea mingii și efectul aerului sunt presupuse.
:::

## În codul tău

Pursuit funcționează la fel pentru amândouă. [Tabelul de aruncări](shooting#fa-ti-tabelul) conține ce ai măsurat cu lansatorul tău, deci rotirea este deja inclusă.

1. Verifică sensul roții cu lansatorul gol. Suprafața care atinge mingea trebuie să se miște spre țintă.
2. Măsoară din nou tot tabelul când schimbi hood-ul, roata sau cât de tare este strânsă mingea. Toate schimbă rotirea.
3. Cu două motoare, așteaptă până când ambele roți au viteza potrivită. Altfel sunt greșite și viteza, și rotirea.

## Încearcă

Deschide simulatorul, mergi la **Robot** și alege **Backspin** sau **Topspin**. **Ultima aruncare, din lateral** din fila **Meci** arată traiectoria. Acolo săriturile nu depind de rotire. Pe un teren real, topspin face mingea să sară înainte după ce atinge ceva, iar backspin o încetinește.
