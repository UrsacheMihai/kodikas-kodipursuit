# Poziția robotului
> `PoseEstimator` transformă citirile odometriei într-o poziție în care poți avea încredere.

## În fiecare buclă

@code pose

Viteza trebuie să fie cea a robotului: cât merge înainte și cât la stânga lui. Pinpoint o raportează față de teren, așa că transform-o întâi, ca în [lecția despre poziție](lesson-position).

## Citiri imposibile

`updateOdometry` returnează false când o citire nu poate fi corectă:

- nu este un număr
- a sărit cu mai mult de 0.20 m sau 0.55 rad într-o singură actualizare

Estimatorul continuă atunci cu ultima viteză bună, timp de cel mult 5 actualizări. După aceea așteaptă o citire bună. `PoseEstimator.getEsdGlitchCount` numără citirile respinse. Dacă numărul tot crește, verifică cablul.

## Poziția de start

`resetPose(fieldPose, rawPose)` spune „robotul este acum aici”. A doua valoare este ce citește odometria în acel moment.

## Adaugă o cameră

Odometria se abate încet. O cameră care vede AprilTag-uri poate corecta puțin poziția cu fiecare imagine.

@code vision

O imagine mută poziția cu cel mult 15 mm, așa că o singură imagine greșită nu poate deruta robotul. Estimatorul ignoră imaginile aflate la mai mult de 0.45 m de poziția odometriei și pe cele făcute în timp ce robotul se rotea repede.

:::note
Verifică întâi doar odometria. O cameră care ascunde o greșeală de odometrie le face pe ambele mai greu de găsit.
:::
