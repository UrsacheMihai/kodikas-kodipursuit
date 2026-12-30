# Unelte matematice
> Puncte, poziții, viteze și ajutoare mici. Sunt Java simplu, deci le poți folosi și în teste.

| Clasă | Păstrează |
|---|---|
| `Vec2d` | un punct sau o direcție |
| `Pose2d` | o poziție și o orientare |
| `ChassisSpeeds` | viteza înainte, la stânga și de rotire |
| `Twist2d` | o mișcare mică |

## De la robot la teren

@code math

Metodele care se termină în `Into` scriu într-un obiect pe care îl ai deja, așa că bucla nu lasă gunoi în memorie.

## Ajutoare pentru manete și unghiuri

@code shaping

`MathUtil.angleDiffRad` primește întâi unghiul dorit și apoi pe cel curent. Folosește-o mereu ca să compari orientări. O simplă scădere greșește la 180°, unde robotul s-ar roti pe drumul lung.
