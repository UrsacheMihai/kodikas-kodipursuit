# Dicționar
> Explicații scurte pentru cuvintele din această documentație. Codul folosește cuvintele englezești, de aceea ele apar primele.

| Cuvânt | Înseamnă |
|---|---|
| Actuator | ceva care se mișcă: un motor sau un servo |
| Alliance (alianță) | partea roșie sau albastră a unui meci |
| Allocation (alocare) | rezervarea memoriei pentru un obiect nou. Biblioteca nu face asta în buclă; în comentarii scrie „0 bytes per tick” |
| AprilTag | un cod pătrat tipărit pe care o cameră îl poate recunoaște |
| Backlash (joc) | jocul dintre roți dințate: una se mișcă puțin înainte ca cealaltă să o urmeze |
| Backspin, topspin | mingea se rotește înapoi sau înainte în timp ce zboară |
| Bulk read, bulk cache | cererea tuturor valorilor unui hub deodată și păstrarea lor |
| Chassis (șasiu) | cadrul robotului cu roțile lui |
| Coasting | continuarea pentru o clipă cu ultima viteză cunoscută |
| Command (comandă) | o singură sarcină pentru robot |
| Curvature radius (raza curburii) | mărimea cercului care încape într-o curbă |
| Curvature (curbură) | cât de strâns se îndoaie o curbă |
| Dead zone (zonă moartă) | mișcarea mică a manetei care este ignorată |
| Deadband | o schimbare mică ignorată intenționat |
| Default command (comandă implicită) | ce face un subsistem când nu îl folosește altceva |
| dt | timpul de la ultima buclă, în secunde |
| EMA, low-pass filter | netezire: valoarea nouă se apropie doar parțial de măsurătoare |
| ESD | o descărcare de electricitate statică, care poate perturba cablurile |
| Extrinsics | unde stă camera pe robot și încotro privește |
| Feedforward | putere dată dinainte pentru că știi că e nevoie de ea, nu din cauza unei erori |
| Field-centric (după teren) | maneta înainte înseamnă departe de cel care conduce, oricum ar fi rotit robotul |
| Heading (orientare) | direcția în care privește robotul |
| Hermite curve | o curbă făcută din două puncte și două direcții |
| Hood | partea unui aruncător care stabilește cât de sus pleacă aruncarea |
| Huber | o metodă de potrivire a măsurătorilor în care câteva valori greșite nu prea strică rezultatul |
| Hysteresis, Schmitt trigger | pornire la o valoare și oprire la alta, ca să nu pâlpâie între ele |
| IMU, gyro (giroscop) | senzorul care măsoară rotirea |
| Knot (nod) | un rând din tabel prin care trece o curbă lină |
| Latency (întârziere) | timpul până când ceva are efect |
| Least squares, OLS | găsirea liniei sau valorii care se potrivește cel mai bine tuturor măsurătorilor |
| Line of sight | linia dreaptă de la turelă la țintă |
| Mecanum | roți cu role înclinate, care lasă robotul să meargă lateral |
| Monotonic cubic, PCHIP | o curbă lină prin rândurile tabelului, care nu trece niciodată peste sau sub cele două rânduri vecine |
| Normalized (normalizat) | adus într-un interval fix, de exemplu de la 0 la 1 |
| NWU | direcțiile folosite aici: x înainte, y la stânga, z în sus |
| Odometry (odometrie) | aflarea poziției măsurând cât s-au rostogolit niște roți mici |
| OpMode | un program pe care îl poți alege pe Driver Station |
| Path, chain (traseu) | tot drumul. Este făcut din segmente. |
| Pod | o roată de odometrie cu senzorul ei |
| Pose | o poziție împreună cu o orientare |
| Power (putere) | cât de tare este acționat un motor, de la −1 la 1 |
| PWM | semnalul care îi spune unui servo poziția. Aici este un număr de la 0 la 1. |
| Quantization (cuantizare) | rotunjirea în trepte, pentru că un senzor nu poate măsura mai fin |
| Residual (rest) | ce rămâne: măsurat minus calculat |
| RMS | mărimea tipică a unei erori, fie ea plus sau minus |
| Robot-centric (după robot) | maneta înainte este direcția în care privește robotul |
| R² | cât de bine se potrivește o linie cu măsurătorile. 1 este perfect. |
| Scheduler | partea care rulează toate comenzile și subsistemele |
| Settle, dwell | a sta liniștit destul timp ca să conteze drept terminat |
| Slew | cât de repede se poate schimba o valoare |
| Slip (patinare) | roțile se învârt fără ca robotul să se miște la fel |
| Stiction | frecarea care trebuie învinsă înainte ca ceva să înceapă să se miște |
| Subsystem (subsistem) | un singur mecanism al robotului |
| Tangent (tangentă) | direcția unei curbe într-un punct |
| Telemetry (telemetrie) | textul de pe Driver Station |
| Tick | o rulare a buclei. La un encoder este o unitate numărată. |
| Time of flight (timp de zbor) | cât timp stă aruncarea în aer |
| Trigger | ceva care pornește comenzi, de exemplu un buton |

## Cuvintele din Java

Vezi aceste cuvinte în fiecare exemplu. Ține mausul peste un cuvânt dintr-un exemplu ca să îi citești rândul.

| Cuvânt | Înțeles |
|---|---|
| `abstract` | neterminat intenționat: altă clasă trebuie să scrie metodele care lipsesc |
| `boolean` | o valoare care este `true` sau `false` |
| `break` | iese imediat din buclă sau din `switch` |
| `case` | una dintre variantele unui `switch` |
| `class` | un plan pentru obiecte: ce știu și ce pot face |
| `double` | un număr cu zecimale, de exemplu 0.35 |
| `else` | ce se întâmplă când condiția din `if` nu este adevărată |
| `extends` | clasa aceasta preia tot de la altă clasă și adaugă părțile ei |
| `false` | nu, oprit, neadevărat |
| `final` | se stabilește o dată și nu se mai schimbă |
| `for` | repetă o parte din cod, de obicei de un număr stabilit de ori |
| `if` | face ceva doar când condiția este adevărată |
| `implements` | clasa promite că are metodele cerute de o interfață |
| `import` | îi spune lui Java de unde vine o clasă, ca să îi poți folosi numele scurt |
| `int` | un număr întreg, de exemplu 4 |
| `long` | un număr întreg cu loc pentru valori foarte mari, de exemplu un timp în nanosecunde |
| `new` | creează un obiect dintr-o clasă |
| `null` | nimic: variabila nu are niciun obiect. Dacă o folosești, OpMode-ul se oprește cu o eroare. |
| `package` | dosarul în care stă clasa |
| `private` | doar clasa aceasta îl poate folosi |
| `protected` | îl pot folosi clasa aceasta și clasele care o extind |
| `public` | îl poate folosi orice altă clasă |
| `return` | încheie metoda și dă înapoi un rezultat |
| `static` | aparține clasei, deci nu ai nevoie de un obiect ca să îl folosești |
| `super` | clasa de deasupra, a cărei variantă de metodă vrei să o apelezi |
| `this` | obiectul în care rulează codul |
| `true` | da, pornit, adevărat |
| `void` | metoda nu dă nimic înapoi |
| `while` | repetă o parte din cod cât timp condiția este adevărată |
| `@Override` | metoda aceasta înlocuiește una din clasa de deasupra. Java verifică dacă numele este corect. |
| `Math` | calculele care vin cu Java, de exemplu `Math.abs` și `Math.hypot` |
| `Math.toRadians` | transformă gradele în radiani, unitatea folosită de bibliotecă pentru unghiuri |
| `Math.toDegrees` | transformă radianii în grade, mai ușor de citit pentru oameni |
| `Math.abs` | mărimea unui număr fără semn: și −3, și 3 dau 3 |
| `Math.max` | cel mai mare dintre două numere |
| `Math.min` | cel mai mic dintre două numere |
| `Math.hypot` | lungimea liniei oblice când știi cât merge în lateral și cât în sus |
| `Math.sqrt` | rădăcina pătrată |
| `Math.cos`, `Math.sin` | cât dintr-o mișcare la un unghi merge înainte și cât merge în lateral |
| `String` | o bucată de text |
| `List` | mai multe obiecte la rând, într-o ordine stabilită |
| `ArrayList` | o listă care crește când adaugi ceva |
| `Arrays` | ajutoare pentru șiruri de valori, de exemplu ca să faci o listă din ele |
| `File` | adresa unui fișier de pe Control Hub sau de pe calculator |
| `BooleanSupplier` | o întrebare cu răspunsul da sau nu, pusă din nou de fiecare dată când e nevoie |
| `DoubleSupplier` | o sursă pentru un număr, citită din nou de fiecare dată când e nevoie |
| `IntSupplier` | o sursă pentru un număr întreg, citită din nou de fiecare dată când e nevoie |
| `NaN` | „nu este un număr”: rezultatul unui calcul imposibil sau al unei citiri care lipsește |

## Clase din programul FTC

Acestea vin cu FTC SDK, nu cu Pursuit.

| Cuvânt | Înțeles |
|---|---|
| `@TeleOp` | pune clasa în lista TeleOp de pe Driver Station |
| `@Autonomous` | pune clasa în lista Autonomous de pe Driver Station |
| `@Disabled` | ascunde OpMode-ul de pe Driver Station |
| `@Test` | marchează o metodă care rulează ca test pe calculator |
| `assertEquals` | testul pică dacă cele două valori nu sunt egale. La numerele cu zecimale, ultima valoare spune cât de mult pot diferi. |
| `HardwareMap` | găsește un motor, un servo sau un senzor după numele din configurația robotului |
| `HardwareMap.get` | îți dă dispozitivul cu acest nume. Un nume greșit oprește OpMode-ul cu o eroare. |
| `DcMotor` | un motor legat la un hub |
| `DcMotorEx` | un motor cu mai multe funcții, de exemplu viteza și curentul lui |
| `DcMotorSimple` | cel mai simplu fel de motor: doar putere și direcție |
| `Servo` | un servo care se rotește până la o poziție de la 0 la 1 |
| `CRServo` | un servo care se rotește continuu, ca un motor mic |
| `AnalogInput` | un senzor care răspunde cu o tensiune |
| `Direction` | dacă puterea pozitivă rotește motorul înainte sau invers |
| `ZeroPowerBehavior` | ce face motorul la puterea 0: `BRAKE` se opune mișcării, `FLOAT` îl lasă să se rotească liber |
| `setZeroPowerBehavior` | alege ce face motorul la puterea 0 |
| `setMode` | alege cum tratează hubul motorul sau îi resetează encoderul |
| `getCurrentPosition` | cât a numărat encoderul de la ultima resetare |
| `RunMode` | cum tratează hubul un motor: putere simplă, viteză păstrată sau resetarea encoderului |
| `VoltageSensor` | măsoară tensiunea bateriei |
| `Gamepad` | manetele și butoanele unui pilot |
| `IMU` | senzorul din hub care măsoară rotirea |
| `GoBildaPinpointDriver` | comunică cu Pinpoint, un calculator mic care citește două poduri și un giroscop |
| `EncoderDirection` | în ce sens crește numărătoarea unui pod |
| `GoBildaOdometryPods` | modelele de poduri pe care Pinpoint le cunoaște deja |
| `DeviceStatus` | dacă Pinpoint este gata sau are un defect |
| `DistanceUnit` | unitatea unei lungimi, de exemplu metri sau inci |
| `AngleUnit` | unitatea unui unghi: radiani sau grade |
| `UnnormalizedAngleUnit` | unitatea unui unghi care poate trece de o rotire completă sau a unei viteze de rotire |
