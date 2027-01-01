# The Look of the Castle's Door

A drawing that moves: [the door of stars](../../suite/wicket/docs/door-of-stars.md) from the shut night over the whirl to the open door. Open `index.html` in any browser. It needs no network and no game. The author has chosen this look, and the game's shader (`suite/wicket/src/main/resources/assets/wicket/shaders/core/stars.fsh`) is made after it.

| In the page | What it does |
|---|---|
| The slider | How far the world has come |
| `?l=0.6&o=0&t=5` after its address | One still picture: how far the world is and how far the door has opened, both 0 to 1, and the seconds that went by |

**To change the look,** change the script `fs` in the page, show it, and then bring the same lines into `stars.fsh`: both have the same parts under the same names. These things differ there: the stones are left out, since the game has its own, and the light on them ends before the picture does. What covers and what only adds light is kept apart. Where the page paints a land, the game paints nothing, so that the real world is seen. And the rows of stars are counted round, so that the sums behind them can begin anew.
