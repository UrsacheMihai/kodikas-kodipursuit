/* A short card for every button, field and choice of the Auto builder, the Simulator and the Log viewer, in English and Romanian.
   The key is the English text of the control. "a:" is only for the Auto builder, "s:" only for the Simulator, "l:" only for the Log viewer. */
(function () {
'use strict';
var TIPS = {
/* both tools */
'Guide': ['Opens the page that explains this tool step by step.', 'Deschide pagina care explică pas cu pas această unealtă.'],
'lang': ['Shows this page in Romanian.', 'Arată această pagină în engleză.'],
'theme': ['Switches between a light and a dark page.', 'Schimbă între pagina luminoasă și cea întunecată.'],
'home': ['Goes to the first page of the Pursuit guide.', 'Te duce la prima pagină a ghidului Pursuit.'],
'Length': ['From the front of the robot to its back, with everything that sticks out.', 'Din fața robotului până în spate, cu tot ce iese în afară.'],
'Width': ['From the left side of the robot to the right, with everything that sticks out.', 'Din partea stângă a robotului până în dreapta, cu tot ce iese în afară.'],
'Turning speed': ['How far the robot can turn in one second. Turn on the spot for a few full circles and divide by the time.', 'Cât se poate roti robotul într-o secundă. Rotește-l pe loc câteva ture complete și împarte la timp.'],
'Acceleration': ['How fast the robot picks up speed. A smaller number is safer, because the wheels slip less.', 'Cât de repede prinde robotul viteză. Un număr mai mic este mai sigur, pentru că roțile patinează mai puțin.'],
'Braking': ['How fast the robot can slow down. With a number that is too high, it drives past its goal.', 'Cât de repede poate încetini robotul. Cu un număr prea mare trece de țintă.'],
'Drive of the robot': ['Which wheels the robot has. This decides how it can move.', 'Ce roți are robotul. De asta depinde cum se poate mișca.'],
'Units': ['The unit of every length and speed on this page. The file and the code do not change.', 'Unitatea pentru toate lungimile și vitezele de pe pagină. Fișierul și codul nu se schimbă.'],
'Centimeters': ['Shows lengths in centimeters.', 'Arată lungimile în centimetri.'],
'Inches': ['Shows lengths in inches. One inch is 2.54 cm.', 'Arată lungimile în inci. Un inci are 2,54 cm.'],
'Red alliance': ['The side of the red teams.', 'Partea echipelor roșii.'],
'Blue alliance': ['The side of the blue teams.', 'Partea echipelor albastre.'],
/* Auto builder */
'a:Save': ['Saves this Auto as a file. Open it on another PC, or in the Simulator.', 'Salvează acest Auto într-un fișier. Îl poți deschide pe alt calculator sau în simulator.'],
'a:Open': ['Opens an Auto file from this page, or a robot file from the Simulator.', 'Deschide un fișier Auto de pe această pagină sau un fișier de robot din simulator.'],
'a:New': ['Starts an empty Auto with the same robot. Undo brings the old one back.', 'Începe un Auto gol, cu același robot. Butonul de anulare îl aduce înapoi pe cel vechi.'],
'undo': ['Takes back your last change. You can also press Ctrl+Z.', 'Anulează ultima schimbare. Poți apăsa și Ctrl+Z.'],
'redo': ['Makes the change again that you took back. You can also press Ctrl+Y.', 'Face din nou schimbarea pe care ai anulat-o. Poți apăsa și Ctrl+Y.'],
'a:Name of the Auto': ['The name of this Auto. The Java class and the file get their names from it.', 'Numele acestui Auto. De la el își iau numele clasa Java și fișierul.'],
'a:Play': ['Plays the Auto on the field. The space bar does the same.', 'Rulează Auto-ul pe teren. Și tasta spațiu face la fel.'],
'a:Pause': ['Stops the picture at this moment. The space bar does the same.', 'Oprește imaginea în acest moment. Și tasta spațiu face la fel.'],
'a:Time in the Auto': ['Drag the bar to see where the robot is at any moment.', 'Trage bara ca să vezi unde este robotul în orice moment.'],
'a:clock': ['The time now and the length of the whole Auto. An Auto period lasts 30 seconds.', 'Timpul de acum și durata întregului Auto. Perioada Auto ține 30 de secunde.'],
'a:Steps': ['What the robot does, one step after the other.', 'Ce face robotul, pas după pas.'],
'a:Robot and field': ['Size and speeds of your robot, the drawing of the field and the other alliance.', 'Dimensiunile și vitezele robotului tău, desenul terenului și cealaltă alianță.'],
'a:Code': ['The finished Java code for Pursuit, Pedro Pathing or Road Runner.', 'Codul Java gata făcut pentru Pursuit, Pedro Pathing sau Road Runner.'],
'a:Drive': ['A step that goes to a point, straight or in a curve.', 'Un pas în care robotul merge la un punct, drept sau în curbă.'],
'a:Turn': ['A step that turns the robot on the spot.', 'Un pas în care robotul se rotește pe loc.'],
'a:Wait': ['A step in which the robot stands still for some time.', 'Un pas în care robotul stă pe loc un timp.'],
'a:Action': ['A step for your mechanisms, such as shooting. You write what happens in the code.', 'Un pas pentru mecanismele tale, de exemplu o aruncare. Tu scrii în cod ce se întâmplă.'],
'a:Start': ['Where the robot stands before the match, and where it looks.', 'Unde stă robotul înainte de meci și încotro privește.'],
'a:Show the example': ['Fills in a finished Auto that you can change.', 'Pune un Auto gata făcut, pe care îl poți schimba.'],
'a:x, to the right': ['How far the middle of the robot is from the left edge of the field.', 'Cât de departe este mijlocul robotului de marginea stângă a terenului.'],
'a:y, up': ['How far the middle of the robot is from the bottom edge of the field, where the audience is.', 'Cât de departe este mijlocul robotului de marginea de jos a terenului, unde este publicul.'],
'a:Direction': ['Where the robot looks at the start. 0° is to the right and 90° is up.', 'Încotro privește robotul la început. 0° este spre dreapta, iar 90° în sus.'],
'a:Turn to': ['Where the robot looks after the turn. 0° is to the right and 90° is up.', 'Încotro privește robotul după rotire. 0° este spre dreapta, iar 90° în sus.'],
'a:How long': ['How many seconds the robot waits.', 'Câte secunde așteaptă robotul.'],
'a:What the robot does': ['A name you choose, such as “shoot”. In the code it becomes a method.', 'Un nume ales de tine, de exemplu „shoot”. În cod devine o metodă.'],
'a:How long it takes': ['How long your mechanism needs. It only changes the time on this page, not your code.', 'Cât timp îi trebuie mecanismului tău. Schimbă doar timpul de pe pagină, nu și codul tău.'],
'a:Path': ['The shape of the way to the end point.', 'Forma drumului până la punctul final.'],
'a:Straight': ['The shortest way, in one line.', 'Drumul cel mai scurt, în linie dreaptă.'],
'a:Curve': ['A bend, for example around the Hive. You can shape it on the field.', 'O curbă, de exemplu pe lângă stup. O poți modela pe teren.'],
'a:Leaves toward': ['The direction in which the robot starts to drive on this curve.', 'Direcția în care pleacă robotul pe această curbă.'],
'a:Arrives toward': ['The direction in which the robot drives when it reaches the end of the curve.', 'Direcția în care merge robotul când ajunge la capătul curbei.'],
'a:The robot looks': ['Where the front of the robot points while it drives.', 'Încotro este îndreptată partea din față a robotului cât timp merge.'],
'a:Heading at the end': ['Where the robot looks when it arrives. 0° is to the right and 90° is up.', 'Încotro privește robotul când ajunge. 0° este spre dreapta, iar 90° în sus.'],
'a:Point x': ['The point the robot looks at, measured from the left edge of the field.', 'Punctul spre care privește robotul, măsurat de la marginea stângă a terenului.'],
'a:Point y': ['The point the robot looks at, measured from the bottom edge of the field.', 'Punctul spre care privește robotul, măsurat de la marginea de jos a terenului.'],
'a:At the end': ['What happens when the robot reaches the end point.', 'Ce se întâmplă când robotul ajunge la punctul final.'],
'a:Stop': ['The robot stops exactly here before the next step begins.', 'Robotul se oprește exact aici înainte de pasul următor.'],
'a:Drive through': ['The robot goes on to the next drive without a stop. This saves time.', 'Robotul trece la drumul următor fără oprire. Așa câștigi timp.'],
'a:Slower here (empty: normal speed)': ['A lower top speed for this drive only, for example while the intake is picking up balls.', 'O viteză maximă mai mică, doar pentru acest drum, de exemplu când intake-ul adună mingi.'],
'a:Action name': ['What starts on the way, such as “intake on”. In the code it becomes a method.', 'Ce pornește pe drum, de exemplu „intake on”. În cod devine o metodă.'],
'a:Before the end': ['How far from the end point the action starts.', 'La ce distanță de punctul final pornește acțiunea.'],
'a:Remove this action': ['Removes this action from the drive.', 'Scoate această acțiune de pe drum.'],
'a:Add an action on the way': ['Starts something while the robot is still driving. A drive can have up to 8.', 'Pornește ceva cât timp robotul încă merge. Un drum poate avea cel mult 8.'],
'a:Move up': ['This step happens one place earlier.', 'Acest pas se face cu un loc mai devreme.'],
'a:Move down': ['This step happens one place later.', 'Acest pas se face cu un loc mai târziu.'],
'a:Duplicate': ['Makes a copy of this step right after it.', 'Face o copie a pasului, imediat după el.'],
'a:Delete': ['Removes this step. Undo brings it back.', 'Șterge pasul. Butonul de anulare îl aduce înapoi.'],
'a:Top speed in Auto': ['The highest speed the robot may use in Auto. Take less than it can reach, so it stays exact.', 'Cea mai mare viteză pe care o folosește robotul în Auto. Alege mai puțin decât poate, ca să rămână precis.'],
'a:Speed sideways, compared with forward (empty: the same)': ['How fast the robot is sideways. 80% means a fifth slower than forward.', 'Cât de repede merge robotul lateral. 80% înseamnă cu o cincime mai încet decât înainte.'],
'a:Give up on a drive after': ['If a drive takes longer than this, for example because another robot is in the way, it ends.', 'Dacă un drum durează mai mult de atât, de exemplu pentru că alt robot stă în cale, el se încheie.'],
'a:After that, the Auto': ['What happens when a drive was given up.', 'Ce se întâmplă când robotul a renunțat la un drum.'],
'a:Ends': ['The robot stops and does nothing more in Auto. This is the safe choice.', 'Robotul se oprește și nu mai face nimic în Auto. Aceasta este varianta sigură.'],
'a:Goes on': ['The next step starts from wherever the robot is.', 'Pasul următor pornește de unde se află robotul.'],
'a:Drawing': ['What is drawn on the field.', 'Ce este desenat pe teren.'],
'a:BIOBUZZ 2026–2027': ['This season’s field with Hives, Flowers and Loading Zones. The page warns before the robot hits a Hive.', 'Terenul din acest sezon, cu stupi, flori și zone de încărcare. Pagina te avertizează înainte ca robotul să lovească un stup.'],
'a:Empty field': ['Only the walls. Good for another season or for practice at home.', 'Doar pereții. Bun pentru alt sezon sau pentru exerciții acasă.'],
'a:Turn by 180° (this season)': ['Moves the whole Auto to the other alliance, the way this season’s field is built.', 'Mută tot Auto-ul la cealaltă alianță, așa cum este construit terenul din acest sezon.'],
'a:Mirror left and right': ['Moves the whole Auto to the other side like in a mirror. For fields that are built that way.', 'Mută tot Auto-ul pe cealaltă parte, ca într-o oglindă. Pentru terenurile construite așa.'],
'a:Library': ['Which library your robot code uses.', 'Ce bibliotecă folosește codul robotului tău.'],
'a:Pursuit': ['Code for the library of this website.', 'Cod pentru biblioteca de pe acest site.'],
'a:Pedro Pathing': ['Code for Pedro Pathing 3.0.2, another free library that follows paths.', 'Cod pentru Pedro Pathing 3.0.2, altă bibliotecă gratuită care urmează trasee.'],
'a:Road Runner': ['Code for Road Runner 1.0, another free library that follows paths.', 'Cod pentru Road Runner 1.0, altă bibliotecă gratuită care urmează trasee.'],
'a:Copy': ['Copies the whole code, so you can paste it in Android Studio.', 'Copiază tot codul, ca să îl lipești în Android Studio.'],
'a:Download': ['Gives you the code as a Java file for the TeamCode folder.', 'Îți dă codul ca fișier Java pentru dosarul TeamCode.'],
'a:Fit the drawing to Road Runner': ['Changes the curves, so that the page shows exactly what Road Runner will drive.', 'Schimbă curbele, ca pagina să arate exact ce va parcurge Road Runner.'],
'a:Open the lesson': ['Opens the page with the classes that this code needs.', 'Deschide pagina cu clasele de care are nevoie acest cod.'],
'a:Open the page about the tank drive': ['Opens the page with the classes that this code needs.', 'Deschide pagina cu clasele de care are nevoie acest cod.'],
'a:Open the page about swerve': ['Shows how to create a swerve drive in your code.', 'Arată cum creezi un șasiu swerve în codul tău.'],
'a:Open the page about drives': ['Shows how to create your drive in the code.', 'Arată cum îți creezi șasiul în cod.'],
'g:s': ['The start of the Auto. Drag it, or use the arrow keys.', 'Începutul Auto-ului. Trage de el sau folosește săgețile.'],
'g:p': ['The end of this drive. Drag it, or use the arrow keys. With Shift it moves ten times as far.', 'Capătul acestui drum. Trage de el sau folosește săgețile. Cu Shift se mută de zece ori mai mult.'],
'g:h': ['Drag this to choose where the robot looks.', 'Trage de acest punct ca să alegi încotro privește robotul.'],
'g:t': ['The robot looks at this point during the whole drive.', 'Robotul privește spre acest punct pe tot drumul.'],
'g:a': ['Bends the beginning of the curve. Farther away makes a wider bend.', 'Îndoaie începutul curbei. Mai departe înseamnă o curbă mai largă.'],
'g:b': ['Bends the end of the curve. Farther away makes a wider bend.', 'Îndoaie sfârșitul curbei. Mai departe înseamnă o curbă mai largă.'],
/* Simulator */
's:New match': ['Ends this match and goes back to the settings.', 'Încheie acest meci și revine la setări.'],
's:Save match': ['Saves the match as a file. You can watch it again on any PC.', 'Salvează meciul într-un fișier. Îl poți revedea pe orice calculator.'],
's:Open': ['Opens a saved match, a robot file or an Auto from the Auto builder.', 'Deschide un meci salvat, un fișier de robot sau un Auto din constructorul de Auto.'],
's:Match': ['What you play, and the points during and after the match.', 'Ce joci, plus punctele din timpul meciului și de după.'],
's:Robot': ['Size, speeds, launcher and intake of your robot.', 'Dimensiunile, vitezele, lansatorul și intake-ul robotului tău.'],
's:Faults': ['Things that can break. Switch one on and practise with it.', 'Lucruri care se pot strica. Pornește unul și exersează cu el.'],
's:Controls': ['All keys and gamepad buttons.', 'Toate tastele și butoanele de gamepad.'],
's:Start': ['Starts the match. Then the keys drive the robot.', 'Pornește meciul. Apoi tastele conduc robotul.'],
's:Play': ['Plays the match again.', 'Redă meciul din nou.'],
's:Pause': ['Stops the clock. A real match never does that.', 'Oprește cronometrul. Un meci real nu face asta niciodată.'],
's:Go on': ['The clock runs again.', 'Cronometrul merge din nou.'],
's:Time in the match': ['Drag the bar to any moment. The marks show hits, misses, TIPS and faults.', 'Trage bara la orice moment. Semnele arată aruncări reușite, ratări, înclinări și defecte.'],
's:Speed of the replay': ['How fast the match is played again.', 'Cât de repede este redat meciul.'],
's:score': ['The points of this alliance if the match ended now.', 'Punctele acestei alianțe dacă meciul s-ar termina acum.'],
's:when': ['The part of the match and the time that is left in it.', 'Partea de meci și timpul rămas din ea.'],
's:load': ['The balls on the robot, at most 4, and whether the intake is running.', 'Mingile de pe robot, cel mult 4, și dacă intake-ul merge.'],
's:Your alliance': ['Which color you play for. Your robot starts on that side.', 'Cu ce culoare joci. Robotul tău pornește din partea aceea.'],
's:Red': ['The red alliance.', 'Alianța roșie.'],
's:Blue': ['The blue alliance.', 'Alianța albastră.'],
's:What to play': ['How much of a match you want to practise.', 'Ce parte din meci vrei să exersezi.'],
's:Whole match': ['30 seconds of Auto, a pause of 8 seconds and 2 minutes of TeleOp.', '30 de secunde de Auto, o pauză de 8 secunde și 2 minute de TeleOp.'],
's:TeleOp': ['Only the 2 minutes in which you drive.', 'Doar cele 2 minute în care conduci tu.'],
's:Practice': ['No clock. Drive and shoot as long as you like.', 'Fără cronometru. Conduci și tragi cât vrei.'],
's:During Auto': ['What your robot does in the first 30 seconds.', 'Ce face robotul tău în primele 30 de secunde.'],
's:Stand still': ['The robot waits until TeleOp.', 'Robotul așteaptă până la TeleOp.'],
's:Run an Auto': ['The robot runs the Auto that you drew in the Auto builder.', 'Robotul rulează Auto-ul desenat de tine în constructorul de Auto.'],
's:I drive': ['You drive in Auto too. Only for practice.', 'Conduci tu și în Auto. Doar pentru antrenament.'],
's:Pushing the stick forward moves the robot': ['What “forward” means when you drive.', 'Ce înseamnă „înainte” când conduci.'],
's:away from you': ['Forward is always away from your place, however the robot is turned. Most drivers find this easier.', 'Înainte înseamnă mereu departe de locul tău, oricum ar fi rotit robotul. Pentru cei mai mulți este mai ușor.'],
's:where it looks': ['Forward is where the front of the robot points, like in a car.', 'Înainte este direcția în care privește robotul, ca la o mașină.'],
's:Look at the field from': ['From which side you see the field.', 'Din ce parte vezi terenul.'],
's:your place': ['As you see it when you stand behind your wall.', 'Așa cum îl vezi când stai în spatele peretelui tău.'],
's:the audience': ['As the audience sees it, like in the Auto builder.', 'Așa cum îl vede publicul, la fel ca în constructorul de Auto.'],
's:First TIP after': ['How many balls make the Hive tip for the first time. The number is assumed.', 'După câte mingi se înclină stupul prima dată. Numărul este presupus.'],
's:Next TIPS after': ['How many balls every later TIP needs. The number is assumed.', 'De câte mingi are nevoie fiecare înclinare următoare. Numărul este presupus.'],
's:End the match': ['Stops here and shows the result.', 'Oprește aici și arată rezultatul.'],
's:Turn by 180°': ['Moves the Auto to your side of the field.', 'Mută Auto-ul în partea ta de teren.'],
's:Left the wall in Auto': ['Points for a robot that no longer touches the wall at the end of Auto.', 'Puncte pentru robotul care nu mai atinge peretele la finalul Auto.'],
's:Parked at the end of Auto': ['Points for a robot that touches its Loading Zone when Auto ends.', 'Puncte pentru robotul care atinge zona lui de încărcare când se termină Auto.'],
's:Hive TIPS': ['Points for every time your Hive tips to the other side.', 'Puncte pentru fiecare înclinare a stupului tău în partea cealaltă.'],
's:Balls in the raised cell': ['Balls that lie in the higher half of your Hive at the end.', 'Mingile care se află la final în jumătatea ridicată a stupului tău.'],
's:Balls in owned Flowers': ['Balls in the Flowers that belong to this alliance at the end.', 'Mingile din florile care sunt la final ale acestei alianțe.'],
's:Lowest NECTAR in a Flower': ['The alliance whose NECTAR lies lowest in a Flower.', 'Alianța al cărei NECTAR se află cel mai jos într-o floare.'],
's:Balls in the Garden': ['Balls that lie in the Garden of this alliance at the end.', 'Mingile care se află la final în grădina acestei alianțe.'],
's:Parked at the end': ['Points for a robot that touches its Loading Zone when the match ends.', 'Puncte pentru robotul care atinge zona lui de încărcare la finalul meciului.'],
's:Total': ['All points together. Fouls are not counted.', 'Toate punctele la un loc. Greșelile de joc nu se punctează.'],
's:Height': ['From the floor to the highest part of the robot.', 'De la podea până la cea mai înaltă parte a robotului.'],
's:Top speed': ['The highest speed of your robot in a straight line. Measure it with a nearly full battery.', 'Cea mai mare viteză a robotului tău în linie dreaptă. Măsoar-o cu bateria aproape plină.'],
's:Speed sideways, compared with forward': ['How fast the robot is sideways. 80% means a fifth slower than forward.', 'Cât de repede merge robotul lateral. 80% înseamnă cu o cincime mai încet decât înainte.'],
's:Who aims': ['What turns toward the Hive before a shot.', 'Ce se întoarce spre stup înainte de o aruncare.'],
's:A turret': ['Only the launcher turns. The robot can drive on.', 'Se rotește doar lansatorul. Robotul poate merge mai departe.'],
's:The robot turns': ['The launcher is fixed, so the whole robot turns toward the Hive.', 'Lansatorul este fix, deci tot robotul se întoarce spre stup.'],
's:The driver': ['Nobody helps. You turn the robot yourself.', 'Nu ajută nimeni. Întorci tu robotul.'],
's:Angle at 1 m': ['How steeply the ball leaves when the Hive is 1 m away. 90° is straight up.', 'Cât de abrupt pleacă mingea când stupul este la 1 m. 90° înseamnă drept în sus.'],
's:Angle at 3 m': ['How steeply the ball leaves when the Hive is 3 m away. In between, the angle changes evenly.', 'Cât de abrupt pleacă mingea când stupul este la 3 m. Între ele, unghiul se schimbă uniform.'],
's:Highest launch speed': ['The fastest shot your launcher can make. It limits how far you can shoot.', 'Cea mai rapidă aruncare a lansatorului tău. De ea depinde cât de departe poți trage.'],
's:Launch height': ['How high above the floor the ball leaves the launcher.', 'La ce înălțime față de podea iese mingea din lansator.'],
's:Shots': ['How many balls your launcher can shoot in one second.', 'Câte mingi poate arunca lansatorul tău într-o secundă.'],
's:The wheel spins the ball': ['Which way the ball turns while it flies.', 'În ce sens se rotește mingea în zbor.'],
's:Backspin': ['The wheel is under the ball. The ball flies farther and flatter.', 'Roata este sub minge. Mingea zboară mai departe și mai drept.'],
's:Topspin': ['The wheel is above the ball. The ball comes down earlier.', 'Roata este deasupra mingii. Mingea coboară mai devreme.'],
's:Amount of spin': ['0% means no spin. At 100% the skin of the ball turns as fast as the ball flies.', '0% înseamnă fără rotire. La 100% suprafața mingii se rotește la fel de repede cum zboară mingea.'],
's:More about spin': ['Opens the guide page about backspin and topspin.', 'Deschide pagina din ghid despre backspin și topspin.'],
's:Spread to the sides': ['How far shots with the same aim differ to the left and right.', 'Cât diferă la stânga și la dreapta aruncările cu aceeași țintire.'],
's:Spread of the speed': ['How much the launch speed differs from shot to shot.', 'Cât diferă viteza de la o aruncare la alta.'],
's:Aims ahead while driving': ['The launcher takes the movement of the robot into account.', 'Lansatorul ține cont de mișcarea robotului.'],
's:Width of the intake': ['How wide the opening is that picks up balls.', 'Cât de lată este deschiderea care adună mingi.'],
's:Picks up': ['How many balls the intake can take in one second.', 'Câte mingi poate lua intake-ul într-o secundă.'],
's:Takes its own NECTAR too': ['The intake also picks up the NECTAR of your alliance, not only POLLEN.', 'Intake-ul adună și NECTAR-ul alianței tale, nu doar POLLEN.'],
's:Takes POLLEN out of the Flowers': ['The intake can empty a Flower when the robot stands in front of it.', 'Intake-ul poate goli o floare când robotul stă în fața ei.'],
's:Can place into the top of a Flower': ['The robot has a mechanism that puts balls into a Flower from above.', 'Robotul are un mecanism care pune mingi într-o floare pe sus.'],
's:Save robot': ['Saves all numbers of your robot as a file.', 'Salvează toate numerele robotului tău într-un fișier.'],
's:Open robot': ['Opens a robot file that you saved before.', 'Deschide un fișier de robot salvat mai devreme.'],
's:Take the numbers from the Auto builder': ['Copies drive, size and speeds from the robot in the Auto builder.', 'Copiază șasiul, dimensiunile și vitezele robotului din constructorul de Auto.'],
's:Example numbers': ['Puts the example robot back. Save yours first if you want to keep it.', 'Pune la loc robotul de exemplu. Salvează-l întâi pe al tău dacă vrei să îl păstrezi.'],
's:The position sensor stops': ['Practise this: notice it, drive by eye and set the position again in a corner.', 'Exersează asta: observă defectul, condu după ochi și corectează poziția într-un colț.'],
's:A dead wheel was moved': ['This happens when something hits a measuring wheel.', 'Se întâmplă când ceva lovește o roată de măsurare.'],
's:The heading drifts': ['This happens with a gyro that was not still while it started.', 'Se întâmplă cu un giroscop care nu a stat nemișcat la pornire.'],
's:Weak battery': ['This happens late in a match, or with an old battery.', 'Se întâmplă spre finalul meciului sau cu o baterie veche.'],
's:One drive motor is dead': ['This happens when a cable comes loose.', 'Se întâmplă când iese un cablu.'],
's:The launcher is too slow': ['This happens with a worn wheel or a weak battery.', 'Se întâmplă cu o roată uzată sau cu o baterie slabă.'],
's:The intake is blocked': ['This happens when a ball gets stuck. Push it out, or play with what you have.', 'Se întâmplă când se blochează o minge. Împinge-o afară sau joacă fără intake.'],
's:One hidden fault in the next match': ['Good practice for the whole team: who finds the fault first?', 'Un exercițiu bun pentru toată echipa: cine găsește primul defectul?'],
's:Show where the robot thinks it is': ['Helps you understand why the robot aims wrong. Switch it off to practise for real.', 'Te ajută să înțelegi de ce robotul țintește greșit. Oprește-o când exersezi pe bune.'],
's:Drive': ['Moves the robot in every direction. A tank drive only goes forward and back.', 'Mișcă robotul în toate direcțiile. Un șasiu tank merge doar înainte și înapoi.'],
's:Turn': ['Turns the robot to the left or right.', 'Rotește robotul la stânga sau la dreapta.'],
's:Slow': ['Hold it to drive slowly and exactly.', 'Ține apăsat ca să mergi încet și precis.'],
's:Shoot (hold)': ['Shoots one ball after the other as long as you hold it.', 'Aruncă minge după minge cât timp ții apăsat.'],
's:Shoot': ['Hold it to shoot one ball after the other.', 'Ține apăsat ca să arunci minge după minge.'],
's:Intake on or off': ['One press starts the intake, the next one stops it.', 'O apăsare pornește intake-ul, următoarea îl oprește.'],
's:Intake': ['Starts the intake or stops it.', 'Pornește sau oprește intake-ul.'],
's:Push balls out (hold)': ['Runs the intake backwards, so the balls leave the robot.', 'Rotește intake-ul invers, ca mingile să iasă din robot.'],
's:Place into a Flower': ['Puts a ball into the Flower in front of the robot.', 'Pune o minge în floarea din fața robotului.'],
's:Flower': ['Puts a ball into the Flower in front of the robot.', 'Pune o minge în floarea din fața robotului.'],
's:Bring in one NECTAR': ['A teammate puts one NECTAR into your Loading Zone, when the rules allow it.', 'Un coechipier pune un NECTAR în zona ta de încărcare, când regulile permit.'],
's:NECTAR': ['A teammate puts one NECTAR into your Loading Zone, when the rules allow it.', 'Un coechipier pune un NECTAR în zona ta de încărcare, când regulile permit.'],
's:I am in a corner': ['Tells the robot that it stands in a corner. From this it knows its position again.', 'Îi spune robotului că stă într-un colț. Așa își află din nou poziția.'],
's:Corner': ['Tells the robot that it stands in a corner. From this it knows its position again.', 'Îi spune robotului că stă într-un colț. Așa își află din nou poziția.'],
's:Trim the aim left or right': ['Moves the aim a little when the shots always miss on the same side.', 'Mută puțin ținta când aruncările ratează mereu în aceeași parte.'],
/* Log viewer */
'l:Open a log': ['Opens one or more CSV files from your robot. They stay on your device.', 'Deschide unul sau mai multe fișiere CSV de la robot. Rămân pe dispozitivul tău.'],
'l:Example': ['Opens a made-up run, so that you can try the page without a robot.', 'Deschide o rulare inventată, ca să poți încerca pagina fără robot.'],
'l:Run': ['Switches between the files you opened.', 'Treci de la un fișier deschis la altul.'],
'l:Run A': ['The run with the solid lines. Switches between the files you opened.', 'Rularea cu linii pline. Treci de la un fișier deschis la altul.'],
'l:Compare with': ['Draws a second run over this one, with dashed lines. Both show the same moment.', 'Desenează a doua rulare peste aceasta, cu linii întrerupte. Ambele arată același moment.'],
'l:Move run B by': ['Use it when the two runs did not start at the same moment. Plus moves run B later, minus moves it earlier.', 'Folosește-l când cele două rulări nu au început în același moment. Plus mută rularea B mai târziu, minus mai devreme.'],
'l:Add a run': ['Opens one more file and compares it with the run you see.', 'Deschide încă un fișier și îl compară cu rularea pe care o vezi.'],
'l:Values': ['Everything the robot wrote down. Tick what you want to see.', 'Tot ce a notat robotul. Bifează ce vrei să vezi.'],
'l:Field': ['Shows the way of the robot on the field.', 'Arată drumul robotului pe teren.'],
'l:Numbers': ['Smallest, largest and average value of the part you see.', 'Valoarea minimă, maximă și medie din partea pe care o vezi.'],
'l:Play': ['Runs through the log at real speed.', 'Parcurge jurnalul la viteza reală.'],
'l:Pause': ['Stops at this moment.', 'Se oprește la acest moment.'],
'l:Whole run': ['Shows everything again, from the first row to the last.', 'Arată din nou totul, de la primul rând la ultimul.'],
'l:Zoom in': ['Shows a shorter part with more detail. You can also drag over a chart.', 'Arată o parte mai scurtă, cu mai multe detalii. Poți și să tragi peste un grafic.'],
'l:Zoom out': ['Shows a longer part of the run.', 'Arată o parte mai lungă din rulare.'],
'l:Time in the run': ['Drag it to any moment.', 'Trage-l la orice moment.'],
'l:Heading': ['The column that says where the robot looks.', 'Coloana care spune încotro privește robotul.'],
'l:x': ['The column with the position from left to right.', 'Coloana cu poziția de la stânga la dreapta.'],
'l:y': ['The column with the position away from the audience.', 'Coloana cu poziția dinspre public spre partea opusă.'],
'l:x and y are in': ['The unit in which the robot wrote its position. If the way is far too big or too small, try another one.', 'Unitatea în care robotul și-a scris poziția. Dacă drumul este mult prea mare sau prea mic, încearcă alta.'],
'l:Heading is in': ['Pursuit counts in radians. A full turn is about 6.28 radians or 360 degrees.', 'Pursuit numără în radiani. O rotație completă are cam 6,28 radiani sau 360 de grade.'],
'l:x = 0 and y = 0 is': ['The place where your robot starts to count. In Pursuit it is a corner of the field.', 'Locul de unde începe robotul să numere. În Pursuit este un colț al terenului.'],
'l:Robot length': ['Only for the picture. Measure from front to back.', 'Doar pentru imagine. Măsoară din față până în spate.'],
'l:Robot width': ['Only for the picture. Measure from left to right.', 'Doar pentru imagine. Măsoară de la stânga la dreapta.'],
'l:Show the BIOBUZZ field': ['Draws the zones, Flowers and Hives of this season. Switch it off for a test in your own room.', 'Desenează zonele, florile și stupii din acest sezon. Oprește-l pentru un test în sala ta.'],
'l:Smallest': ['The lowest value in the part you see.', 'Cea mai mică valoare din partea pe care o vezi.'],
'l:Largest': ['The highest value in the part you see.', 'Cea mai mare valoare din partea pe care o vezi.'],
'l:Average': ['The average over time in the part you see.', 'Media în timp din partea pe care o vezi.'],
'l:Time on': ['How much of the time it was on.', 'Cât din timp a fost pornit.'],
'l:Switched on': ['How many times it went from off to on.', 'De câte ori a trecut din oprit în pornit.'],
'l:Length': ['How long the run took, from the first row to the last.', 'Cât a durat rularea, de la primul rând la ultimul.'],
'l:Rows': ['Each row is one moment that the robot wrote down.', 'Fiecare rând este un moment notat de robot.'],
'l:Longest time between two rows': ['If this is much longer than the others, the robot had a slow loop at that moment.', 'Dacă este mult mai lung decât celelalte, robotul a avut atunci o buclă lentă.']
};
var W = window.KodiWords, own = document.getElementById('p-match') ? 's:' : document.getElementById('plots') ? 'l:' : 'a:', tip = document.createElement('div'), shown = null, wait = 0;
tip.id = 'tip'; tip.hidden = true; tip.setAttribute('role', 'tooltip'); document.body.appendChild(tip);
function find(key) { return key ? TIPS[own + key] || TIPS[key] || null : null; }
/* The page shows the text in one of two languages. The keys are English. */
function known(text) {
  text = (text || '').trim(); if (!text) return null;
  if (W.lang !== 'ro') return find(text);
  for (var en in W.ro) if (W.ro[en] === text && find(en)) return find(en);
  return find(text);
}
var ID = {undo: 'undo', redo: 'redo', theme: 'theme', lang: 'lang', home: 'home', clock: 'clock', load: 'load', when: 'when'};
function first(e) { for (var n = e.firstChild; n; n = n.nextSibling) { var s = n.nodeType === 3 ? n.data : /^(SPAN|B)$/.test(n.nodeName) ? first(n) : ''; if (s && s.trim()) return s; } return ''; }
/* The nearest control with a text of its own. A choice without one takes the text of its group. */
function about(e) {
  for (; e && e !== document.body; e = e.parentElement) {
    var t = e.id === 'when' || e.id !== 'clock' || own === 'a:' ? find(ID[e.id]) : null, g = e.getAttribute('data-g');
    if (!t && g) t = TIPS['g:' + g.charAt(0)];
    if (!t && e.parentElement && e.parentElement.id === 'score' && e.id !== 'when') t = find('score');
    if (!t && /^(BUTTON|LABEL|A|TH|DIV|INPUT)$/.test(e.nodeName)) t = known(e.getAttribute('aria-label')) || (/^(DIV|INPUT)$/.test(e.nodeName) ? null : known(first(e)));
    if (!t && e.nodeName === 'TR') { var h = e.querySelector('th[scope=row]'); if (h) t = known(h.textContent.replace(/ \([^()]*\)$| · [AB]$/, '')); }
    if (t) return {at: e, text: t[W.lang === 'ro' ? 1 : 0]};
  }
  return null;
}
function hide() { clearTimeout(wait); tip.hidden = true; if (shown) shown.removeAttribute('aria-describedby'); shown = null; }
function show(f) {
  if (!f.at.isConnected) return;
  tip.textContent = f.text; tip.hidden = false; shown = f.at; f.at.removeAttribute('title'); f.at.setAttribute('aria-describedby', 'tip');
  var r = f.at.getBoundingClientRect(), h = tip.offsetHeight, w = tip.offsetWidth;
  tip.style.left = Math.max(8, Math.min(r.left, innerWidth - w - 8)) + 'px';
  tip.style.top = (r.bottom + h + 14 < innerHeight ? r.bottom + 8 : Math.max(8, r.top - h - 8)) + 'px';
}
/* A finger has no hover, and a card would cover the buttons of the game. */
var finger = false;
['pointerdown', 'pointermove'].forEach(function (n) { document.addEventListener(n, function (e) { finger = e.pointerType === 'touch'; }, {passive: true, capture: true}); });
function over(e) {
  if (finger) { hide(); return; }
  var f = e.target.nodeType === 1 ? about(e.target) : null;
  if (f && f.at === shown) return;
  hide(); if (f && !(e.buttons)) wait = setTimeout(function () { show(f); }, 450);
}
document.addEventListener('mouseover', over);
document.addEventListener('focusin', function (e) { if (e.target.matches(':focus-visible') && e.target.id !== 'field') over(e); else hide(); });
['pointerdown', 'focusout', 'mouseleave', 'keydown', 'wheel', 'scroll'].forEach(function (n) { document.addEventListener(n, hide, {passive: true, capture: true}); });
window.KodiTips = {all: TIPS, about: about};
})();
