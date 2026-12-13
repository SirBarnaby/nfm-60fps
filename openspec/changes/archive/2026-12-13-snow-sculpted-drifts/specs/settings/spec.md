## ADDED Requirements

### Requirement: Snow deformation quality
The settings SHALL offer a snow deformation quality, as Forza Horizon 3 does: Low, Medium, High and Ultra, from coarse marks kept near the cars to fine marks kept far out; the higher, the finer the snow the cars press and the farther the marks are kept and drawn. It changes the look only. (Owner, 2026-12-12: "we could have a deformation quality option in the settings menu. For the snow, I mean, for example, the way it is in Forza Horizon 3, that there is a snow deformation quality selection.")

#### Scenario: Check: each quality
- **WHEN** the same car presses the same ruts at Low, Medium, High and Ultra
- **THEN** each step up presses the snow in finer cells and keeps and draws them farther out; the setting is in the in-game settings, the developer console and as `-Dnfm.snowdeform`, it is kept for the next start, and hidden test runs use High
