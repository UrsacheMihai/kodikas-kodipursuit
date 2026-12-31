# Backspin and topspin
> A wheel does not only push the ball, it also makes it turn. The side of the wheel decides which way.

<svg viewBox="0 0 490 230" role="img" aria-label="Backspin and topspin: the wheel is under the ball or above it." style="width:100%;height:auto;max-width:560px;display:block;margin:20px 0" fill="none" stroke="currentColor" stroke-width="3" font-size="18"><circle cx="95" cy="125" r="22" fill="#fd0" stroke="none"/><circle cx="95" cy="185" r="38"/><path d="M45 101H145"/><path d="M79 161L111 161M101 155L111 161L101 167"/><path d="M129 125L185 125M175 119L185 125L175 131"/><path d="M232 137L232 103M226 113L232 103L238 113"/><circle cx="205" cy="125" r="16" fill="#fd0" stroke="none"/><g fill="currentColor" stroke="none"><text x="4" y="20" font-weight="700">Backspin</text><text x="73" y="198">wheel</text><text x="152" y="106">hood</text></g><circle cx="345" cy="125" r="22" fill="#fd0" stroke="none"/><circle cx="345" cy="65" r="38"/><path d="M295 149H395"/><path d="M329 89L361 89M351 83L361 89L351 95"/><path d="M379 125L435 125M425 119L435 125L425 131"/><path d="M482 113L482 147M488 137L482 147L476 137"/><circle cx="455" cy="125" r="16" fill="#fd0" stroke="none"/><g fill="currentColor" stroke="none"><text x="254" y="20" font-weight="700">Topspin</text><text x="323" y="62">wheel</text><text x="402" y="154">hood</text></g></svg>

## Two kinds of shooter

| Where the wheel is | Spin | In the air |
|---|---|---|
| under the ball, with the hood above | backspin | the air lifts the ball a little, so it flies longer |
| above the ball, with the hood below | topspin | the air pushes the ball down, so it needs a little more speed |

Some teams call the second one an undershooter, because the ball runs under the wheel.

## How much spin

The ball touches two surfaces. Its speed is the average of both, and the difference makes it turn:

- **speed** = (wheel + other side) ÷ 2
- **spin** = (wheel − other side) ÷ (wheel + other side)

| The other side | Spin |
|---|---|
| a hood that stands still | up to 100%, and the ball flies half as fast as the surface of the wheel |
| a second wheel, half as fast | about 33% |
| a second wheel, just as fast | none |

At 100% the skin of the ball turns as fast as the ball flies. A real ball slips and gets squeezed, so expect less.

With two motors you can choose both, the speed and the spin:

@code spinwheels

## Which one is better

The [Simulator](tools) gives these numbers for a shot from 2 m into the Hive, launched at 57.5° from 35 cm above the floor:

| | Launch speed | Flight time | Falls into the opening at | Between 3% too slow and 3% too fast |
|---|---|---|---|---|
| 100% backspin | 6.08 m/s | 0.70 s | 33° | 27 cm difference in height |
| No spin | 6.14 m/s | 0.66 s | 28° | 24 cm |
| 100% topspin | 6.25 m/s | 0.61 s | 23° | 21 cm |

- **Backspin** comes down more steeply, which helps with an opening that faces up.
- **Topspin** arrives sooner and forgives a wrong wheel speed a little better. It arrives flatter, so close to the goal it can hit the lower edge.

The difference is small. A steady wheel speed and a hood that does not move matter more than the kind of spin. Choose the shooter that is easier to build and to feed on your robot.

:::warn
These numbers are calculated, not measured. The weight of the ball and the effect of the air are assumed.
:::

## In your code

Pursuit works the same way for both. The [shot table](shooting#make-your-table) holds what you measured with your own shooter, so the spin is already in it.

1. Check the direction of the wheel with an empty shooter. The surface that touches the ball must move toward the goal.
2. Measure the whole table again when you change the hood, the wheel or the squeeze. All of them change the spin.
3. With two motors, wait until both wheels are up to speed. Otherwise speed and spin are both wrong.

## Try it

Open the Simulator, go to **Robot** and choose **Backspin** or **Topspin**. **Last shot from the side** in the **Match** tab shows the path. Bounces there do not depend on spin. On a real field, topspin makes a ball jump forward after a bounce, and backspin slows it down.
