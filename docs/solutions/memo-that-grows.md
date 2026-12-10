# A memo array that grows under a caller

*10 Dec 2026, in `Gusts`.*

The wind keeps running sums of its strength and way, one entry a tick,
filled lazily and grown with `Arrays.copyOf` as a race goes on. A helper
took the array as a local before asking for a later tick; the ask grew the
memo, so the helper went on reading the old, shorter copy: an
`ArrayIndexOutOfBoundsException` 2,240 ticks into a race, and wrong sums
before that. Keep the rows in one `double[][]` and pass row indices, never
the arrays themselves; start the fill at index 1 (entry 0 is the start),
or the first tick is counted twice.

A check that only looks at the first minute of a race will not find this:
`WeatherCheck`'s wind check runs two minutes and compares with sums added
up from the start.
