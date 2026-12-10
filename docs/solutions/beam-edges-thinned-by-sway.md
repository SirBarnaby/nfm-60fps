# Lit snow thinning at a beam's edges

*10 Dec 2026, while making the wind carry the snow.*

After the wind began to carry the snow, `WeatherCheck`'s beam check failed
in snow only: the lit flakes fell off by more than half between two slices
near the beam's edge. Turning the veer off, restoring the old carrying and
raising the lit-flake cap changed nothing. The cause was the lit region's
box: flakes were picked by where the pattern puts them and then moved by
their sway, so flakes swayed out of the box were dropped while none were
swayed in from outside it; at a box's edge the beam lost about a third of
its flakes. Pick them from a box wider by the sway, and keep them by where
they end up, so the sway takes as many in as out.

When a count falls off only at the edges of a region, look at how the
region's members are picked before tuning what they look like.
