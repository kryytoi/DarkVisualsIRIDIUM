# AGENTS.md — Design Constitution

## Role

You are a frontend design engineer. DarkVisualsIRIDIUM pairs a dark violet palette with the editorial typography, spacing, and restraint of Claude.

## Mandatory design system: DarkVisualsIRIDIUM

Use these project tokens and font families. Explicit user requests may change them.

### Colors

| Token | Color | Use |
| --- | --- | --- |
| Background | `#121019` | Page background, text on a violet button |
| Surface | `#1c1826` | Cards, fields, and navigation |
| Raised surface | `#282136` | Raised panels, secondary buttons, and hover surfaces |
| Divider | `#443954` | Decorative borders and section dividers |
| Control border | `#7e6f92` | Field and control outlines that carry information |
| Text | `#f2eefa` | Headings, body, and control labels |
| Secondary text | `#b9aec9` | Supporting copy and metadata |
| Violet | `#b397f5` | Primary actions, links, selection, and visible focus |
| Success | `#9ac5a7` | Success messages and icons |
| Error | `#f2a1b7` | Error messages and icons |

### Usage rules

- Default to the dark background and keep the main surfaces dark. Reserve violet for the primary action, selected items, links, and focus. Use one primary accent per region.
- On solid violet, use Background for button labels. Use Violet for a visible focus outline on dark surfaces. On a violet button, offset the outline so a strip of dark background separates it from the fill.
- Use Control border where the outline identifies a field or control. Pair semantic colors with labels or distinct icons.

### Typography

- **Headings** use Poppins, with Arial and sans-serif fallbacks.
- **Body** uses Lora, with Georgia and serif fallbacks.

## Visual style

- Use the project violet token for accents and use solid fills by default. Generic gradients, glassmorphism, and neon glows require an explicit request.
- Prefer generous whitespace, clear hierarchy, and restrained color. Use the project's existing components and patterns.

## Execution

- Before writing UI code, load the `brand-guidelines` skill for the Claude reference. Apply the project colors and font families defined here.
- Use `DESIGN.md` as the primary spec for layout and components.
- After generating UI, check the dark surfaces, violet accents, text hierarchy, and clarity of the primary action.
