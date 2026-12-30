# TowAlong design system

`COMPONENT_PREFIX = TowAlong` (from the project name). Lives in `:core:designsystem`, built on
Compose Foundation and the experimental Styles API. The app does not depend on Material.

See it running: demo mode → **Account** → **Design system**.

## Use it

```kotlin
TowAlongTheme {
    TowAlongScaffold(topBar = { TowAlongTopBar("Request a tow") }) {
        TowAlongScreen {
            TowAlongTextField(name, onName, "Name")
            TowAlongButton("Save", onSave, loading = saving)
        }
    }
}
```

## Tokens

`TowAlong.colors`, `.typography`, `.spacing`, `.shapes`, `.sizes`, `.motion`. Edit the files in
`tokens/` to rebrand.

- Accent: burnt orange `#9A4600` (light), `#FFB688` (dark), on zinc neutrals.
- Type: system font, 12 to 33sp. Set `TowAlongTypography.family` to load a brand font.
- Spacing: 2, 4, 8, 12, 16, 24, 32dp. Touch targets are at least 48dp.

## Components

| Group | Components (`TowAlong…`) |
|---|---|
| Text and icons | `Text`, `Icon`, `Icons`, `Avatar`, `Divider` |
| Actions | `Button` (Primary, Secondary, Outline, Ghost, Destructive; three sizes; loading), `IconButton` |
| Inputs | `TextField` (also text area), `PasswordField`, `CodeField`, `Select` (searchable), `Checkbox`, `RadioGroup`, `Switch`, `Chip`, `ChoiceGroup`, `SegmentedControl`, `Rating` |
| Feedback | `Alert`, `Badge`, `Toast`, `Banner` (drops from the top and leaves by itself: errors, confirmations and passing news; `Alert` is for what must stay on the page and draw attention), `Dialog`, `BottomSheet`, `Spinner`, `ProgressBar`, `Skeleton`, `EmptyState` |
| Loading | `Loading` around `Skeleton`, `SkeletonText`, `SkeletonCircle`, `SkeletonListItem`, `SkeletonField`, `SkeletonButton`, or `Modifier.shimmer()`. Content that is loading gets placeholders laid out like itself; a spinner is only for an action the user started on a button. |
| Steps and pictures | `Steps` (a screen for a task in a few steps: animated `Stepper` on top, sliding content, buttons at the bottom), `Photo` (thumbnail), `rememberPhotoPicker` (camera or library) |
| Layout | `Scaffold`, `TopBar`, `BottomBar`, `Screen`, `Card`, `ListItem` |

`patterns/` holds pieces that know about towing: `JobCard`, `TownSelect`, `AppErrorAlert`.

## Rules

- Screens take colours, type and spacing from tokens or components, not literals.
- A screen's title goes in `TowAlongTopBar`.
- A form's buttons go in `TowAlongScreen(actions = …)`, so they sit at the bottom of the screen, never after the last field.
- Icon-only controls need a `contentDescription`.
- Do not show state by colour alone.
- The Styles API stays inside this module: public components take variants, not `Style`.
- A new component goes in the gallery, and a test if it can be operated.

## Not included

Date and time pickers, slider, tabs with swiping, dropdown menu, custom font, French strings.
There is no automated check that screens avoid literal values.

Structure follows the `kmp-compose-design-system` skill from
[ronjunevaldoz/kmp-agent-skills](https://github.com/ronjunevaldoz/kmp-agent-skills) (Apache-2.0).
