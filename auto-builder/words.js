/* Romanian for every English text of the page. A missing line shows up as English and in KodiWords.missing. */
(function (root) {
'use strict';
var ro = {
'Auto builder': 'Constructor de Auto', 'POLLEN first for now. More NECTAR support is coming soon.': 'Deocamdată totul este gândit întâi pentru POLLEN. Mai mult suport pentru NECTAR vine în curând.', 'Guide': 'Ghid', 'UP': 'SUS', 'Robot opened': 'Am deschis robotul', 'Red alliance': 'Alianța roșie', 'Blue alliance': 'Alianța albastră', 'Save': 'Salvează', 'Open': 'Deschide', 'New': 'Nou', 'Steps': 'Pași', 'Robot and field': 'Robot și teren', 'Code': 'Cod', 'Undo': 'Anulează', 'Redo': 'Refă',
'Change between light and dark': 'Schimbă între luminos și întunecat', 'Kodi Pursuit, first page': 'Kodi Pursuit, prima pagină', 'Name of the Auto': 'Numele Auto-ului',
'Show the example': 'Arată exemplul', 'Play': 'Pornește', 'Pause': 'Pauză', 'Time in the Auto': 'Momentul din Auto', '{0} of {1} s': '{0} din {1} s',
'Drive': 'Condu', 'Turn': 'Rotește', 'Wait': 'Așteaptă', 'Action': 'Acțiune', 'Start': 'Start', 'to': 'până la', 'curve': 'curbă', 'straight': 'drept', 'without a stop': 'fără oprire', 'to {0}°': 'la {0}°', 'looks to {0}°': 'privește la {0}°', 'no name yet': 'încă fără nume',
'Add after step {0}:': 'Adaugă după pasul {0}:', 'Add:': 'Adaugă:', 'Double-click the field to drive there. Drag the round points to move them.': 'Fă dublu clic pe teren ca robotul să conducă acolo. Trage de punctele rotunde ca să le muți.',
'x, to the right': 'x, spre dreapta', 'y, up': 'y, în sus', 'Direction': 'Direcție', 'Path': 'Traseu', 'Straight': 'Drept', 'Curve': 'Curbă', 'Leaves toward': 'Pleacă spre', 'Arrives toward': 'Ajunge spre',
'Drag the two squares on the field to bend the curve. A longer arm makes a wider bend.': 'Trage de cele două pătrate de pe teren ca să îndoi curba. Un braț mai lung face o curbă mai largă.',
'The robot looks': 'Robotul privește', 'along the path': 'de-a lungul traseului', 'the same way as before': 'la fel ca înainte', 'and turns evenly to': 'și se rotește uniform până la', 'at a point': 'spre un punct',
'Heading at the end': 'Direcția la sfârșit', 'Point x': 'Punct x', 'Point y': 'Punct y', 'At the end': 'La sfârșit', 'Stop': 'Oprește', 'Drive through': 'Trece mai departe',
'The robot can only drive through when another drive follows and one of the two is a curve.': 'Robotul poate trece mai departe doar dacă urmează alt pas „Condu” și unul dintre cei doi este o curbă.',
'Slower here (empty: normal speed)': 'Mai încet aici (gol: viteza normală)', 'On the way': 'Pe drum', 'Action name': 'Numele acțiunii', 'Before the end': 'Înainte de sfârșit', 'Add an action on the way': 'Adaugă o acțiune pe drum',
'Remove this action': 'Șterge această acțiune', 'Turn to': 'Rotește până la', 'How long': 'Cât timp', 'What the robot does': 'Ce face robotul', 'How long it takes': 'Cât durează',
'In the code this is a method with the same name. You fill it with your own commands.': 'În cod, aceasta este o metodă cu același nume. Tu scrii în ea comenzile tale.',
'Move up': 'Mută mai sus', 'Move down': 'Mută mai jos', 'Duplicate': 'Duplică', 'Delete': 'Șterge',
'Robot': 'Robot', 'Length': 'Lungime', 'Width': 'Lățime', 'Top speed in Auto': 'Viteza maximă în Auto', 'Acceleration': 'Accelerație', 'Braking': 'Frânare', 'Turning speed': 'Viteza de rotire', 'Give up on a drive after': 'Renunță la un drum după',
'These are example numbers. Measure your own robot, or the times will be wrong.': 'Acestea sunt numere de exemplu. Măsoară robotul tău, altfel timpii vor fi greșiți.',
'Field': 'Teren', 'Drawing': 'Desen', 'Empty field': 'Teren gol', 'Units': 'Unități', 'Centimeters': 'Centimetri', 'Inches': 'Inci', 'Other alliance': 'Cealaltă alianță',
'Changes the whole Auto to the other side of the field.': 'Mută tot Auto-ul pe cealaltă parte a terenului.', 'Turn by 180° (this season)': 'Rotește cu 180° (sezonul acesta)', 'Mirror left and right': 'Oglindește stânga-dreapta',
'(0, 0) is the bottom left corner of the field, seen from the audience. 0° points right and 90° points up.': '(0, 0) este colțul din stânga jos al terenului, văzut dinspre public. 0° este spre dreapta, iar 90° în sus.',
'Copy': 'Copiază', 'Copied': 'Copiat', 'Select it by hand': 'Selectează manual', 'Download': 'Descarcă', 'Library': 'Bibliotecă',
'Needs Kodi Pursuit 1.0.0 and the classes Robot, FollowPath and WaitSeconds from the lessons.': 'Are nevoie de Kodi Pursuit 1.0.0 și de clasele Robot, FollowPath și WaitSeconds din lecții.', 'Open the lesson': 'Deschide lecția',
'Needs Pedro Pathing 3.0.2 and your own tuned Constants class from its Quickstart. Pedro Pathing takes its speeds from there, not from this page.': 'Are nevoie de Pedro Pathing 3.0.2 și de clasa ta Constants, deja reglată, din Quickstart. Pedro Pathing ia vitezele de acolo, nu de pe această pagină.',
'Needs Road Runner 1.0 and the tuned MecanumDrive class from its Quickstart.': 'Are nevoie de Road Runner 1.0 și de clasa MecanumDrive, deja reglată, din Quickstart.',
'Try it slowly first, with free space around the robot and a finger on STOP. The screen shows a simulation, not your robot.': 'Încearcă întâi încet, cu spațiu liber în jurul robotului și cu degetul pe STOP. Ecranul arată o simulare, nu robotul tău.',
'Road Runner chooses the length of the arms itself. Its path differs from your drawing by up to {0}.': 'Road Runner alege singur lungimea brațelor. Traseul lui diferă de desenul tău cu până la {0}.', 'Fit the drawing to Road Runner': 'Potrivește desenul cu Road Runner',
'Road Runner cannot look at a point. It turns evenly to the last direction instead.': 'Road Runner nu poate privi spre un punct. În schimb, se rotește uniform până la ultima direcție.',
'Road Runner turns smoothly between drives without a stop, so the robot may look a little different on the way.': 'Road Runner se rotește lin între drumurile fără oprire, așa că pe drum robotul poate privi puțin diferit.',
'Road Runner turns on the spot before a drive that looks along the path.': 'Road Runner se rotește pe loc înaintea unui drum pe care privește de-a lungul traseului.',
'This code leaves out your slower speeds. Set speeds in your Constants class.': 'În acest cod lipsesc vitezele tale mai mici. Setează vitezele în clasa ta Constants.',
'Two actions become the same method {0}(): {1}': 'Două acțiuni devin aceeași metodă {0}(): {1}',
'Simulated. A real robot takes longer and is less exact.': 'Simulat. Un robot real durează mai mult și este mai puțin exact.', 'Step {0}': 'Pasul {0}', 'Speed {0} m/s': 'Viteză {0} m/s',
'Field from above. The points can be dragged or moved with the arrow keys.': 'Terenul văzut de sus. Punctele pot fi trase sau mutate cu săgețile.', 'Start of the Auto': 'Începutul Auto-ului', 'End of step {0}': 'Sfârșitul pasului {0}', 'Heading at the start': 'Direcția la start', 'Heading after step {0}': 'Direcția după pasul {0}',
'Direction in which the curve leaves': 'Direcția în care pleacă curba', 'Direction in which the curve arrives': 'Direcția din care ajunge curba', 'Point to look at': 'Punctul spre care privește', 'Audience': 'Public',
'The Auto takes longer than 90 s. The rest is not simulated.': 'Auto-ul durează peste 90 s. Restul nu este simulat.', 'The Auto takes {0} s. Only {1} s are allowed.': 'Auto-ul durează {0} s. Sunt permise doar {1} s.',
'The robot hits the wall.': 'Robotul lovește peretele.', 'The robot hits a foot of the Hive.': 'Robotul lovește un picior al stupului (Hive).', 'The robot does not arrive within {0} s and gives up.': 'Robotul nu ajunge în {0} s și renunță.',
'Half a turn can go left or right. Use 175° instead of 180° to choose the side.': 'O jumătate de rotație poate merge spre stânga sau spre dreapta. Folosește 175° în loc de 180° ca să alegi partea.', 'This drive has no length. Move its end point.': 'Acest drum nu are lungime. Mută-i punctul de sfârșit.',
'The robot starts this drive turned {0}° away. Add a Turn before it.': 'Robotul începe acest drum întors cu {0}° față de direcția lui. Adaugă înainte un pas „Rotește”.', 'An action on the way has no name.': 'O acțiune de pe drum nu are nume.', 'This action has no name.': 'Această acțiune nu are nume.',
'More than {0} drives without a stop. Let the robot stop once in between.': 'Peste {0} drumuri fără oprire. Lasă robotul să se oprească o dată între ele.',
'This is not an Auto file from this page.': 'Acesta nu este un fișier Auto de pe această pagină.', 'New Auto. Undo brings the old one back.': 'Auto nou. „Anulează” îl aduce înapoi pe cel vechi.', 'Opened {0}': 'Am deschis {0}', 'An Auto has at most {0} steps.': 'Un Auto are cel mult {0} pași.'
};
var W = root.KodiWords = {lang: 'en', missing: [], ro: ro};
root.T = function (s, values) { var t = s; if (W.lang === 'ro') { t = ro[s]; if (t === undefined) { t = s; if (W.missing.indexOf(s) < 0) W.missing.push(s); } } return t.replace(/\{(\d)\}/g, function (a, i) { return values && values[i] !== undefined ? values[i] : a; }); };
})(window);
