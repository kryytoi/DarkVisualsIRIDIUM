# DarkVisualsIRIDIUM Design System

## 1. Visual Theme & Atmosphere

DarkVisualsIRIDIUM uses a near-black violet canvas, layered dark surfaces, and a muted violet accent. The editorial influence from Claude shows in the type hierarchy, breathing room, and organic illustrations. Use solid surfaces, thin rings, and clear ordering of actions.

## 2. Color Palette & Roles

The authoritative tokens are defined in `AGENTS.md`. Use this palette in UI examples and components.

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

Keep large surfaces dark. Use Violet as the primary accent and the two status colors for their semantic roles. The Violet fill with Background text has 7.78:1 contrast. Violet on Raised surface has 6.36:1 contrast. Use Control border for boundaries that identify controls and use Divider for decorative separation.

## 3. Typography Rules

Use the project font stacks from `AGENTS.md`. The Anthropic families below identify the visual reference for the role sizes and proportions.

### Font Family
- **Headline**: `Anthropic Serif`, with fallback: `Georgia`
- **Body / UI**: `Anthropic Sans`, with fallback: `Arial`
- **Code**: `Anthropic Mono`, with fallback: `Arial`

*Note: These are custom typefaces. For external implementations, Georgia serves as the serif substitute and system-ui/Inter as the sans substitute.*

### Hierarchy

| Role | Font | Size | Weight | Line Height | Letter Spacing | Notes |
|------|------|------|--------|-------------|----------------|-------|
| Display / Hero | Anthropic Serif | 64px (4rem) | 500 | 1.10 (tight) | normal | Maximum impact, book-title presence |
| Section Heading | Anthropic Serif | 52px (3.25rem) | 500 | 1.20 (tight) | normal | Feature section anchors |
| Sub-heading Large | Anthropic Serif | 36–36.8px (~2.3rem) | 500 | 1.30 | normal | Secondary section markers |
| Sub-heading | Anthropic Serif | 32px (2rem) | 500 | 1.10 (tight) | normal | Card titles, feature names |
| Sub-heading Small | Anthropic Serif | 25–25.6px (~1.6rem) | 500 | 1.20 | normal | Smaller section titles |
| Feature Title | Anthropic Serif | 20.8px (1.3rem) | 500 | 1.20 | normal | Small feature headings |
| Body Serif | Anthropic Serif | 17px (1.06rem) | 400 | 1.60 (relaxed) | normal | Serif body text (editorial passages) |
| Body Large | Anthropic Sans | 20px (1.25rem) | 400 | 1.60 (relaxed) | normal | Intro paragraphs |
| Body / Nav | Anthropic Sans | 17px (1.06rem) | 400–500 | 1.00–1.60 | normal | Navigation links, UI text |
| Body Standard | Anthropic Sans | 16px (1rem) | 400–500 | 1.25–1.60 | normal | Standard body, button text |
| Body Small | Anthropic Sans | 15px (0.94rem) | 400–500 | 1.00–1.60 | normal | Compact body text |
| Caption | Anthropic Sans | 14px (0.88rem) | 400 | 1.43 | normal | Metadata, descriptions |
| Label | Anthropic Sans | 12px (0.75rem) | 400–500 | 1.25–1.60 | 0.12px | Badges, small labels |
| Overline | Anthropic Sans | 10px (0.63rem) | 400 | 1.60 | 0.5px | Uppercase overline labels |
| Micro | Anthropic Sans | 9.6px (0.6rem) | 400 | 1.60 | 0.096px | Smallest text |
| Code | Anthropic Mono | 15px (0.94rem) | 400 | 1.60 | -0.32px | Inline code, terminal |

### Principles
- **Serif for authority, sans for utility**: Anthropic Serif carries all headline content with medium weight (500), giving every heading the gravitas of a published title. Anthropic Sans handles all functional UI text — buttons, labels, navigation — with quiet efficiency.
- **Single weight for serifs**: All Anthropic Serif headings use weight 500 — no bold, no light. This creates a consistent "voice" across all headline sizes, as if the same author wrote every heading.
- **Relaxed body line-height**: Most body text uses 1.60 line-height — significantly more generous than typical tech sites (1.4–1.5). This creates a reading experience closer to a book than a dashboard.
- **Tight-but-not-compressed headings**: Line-heights of 1.10–1.30 for headings are tight but never claustrophobic. The serif letterforms need breathing room that sans-serif fonts don't.
- **Micro letter-spacing on labels**: Small sans text (12px and below) uses deliberate letter-spacing (0.12px–0.5px) to maintain readability at tiny sizes.

## 4. Component Stylings

### Buttons

**Secondary**
- Background: Raised surface (`#282136`)
- Text: Text (`#f2eefa`)
- Padding: 0px 12px 0px 8px for icon-first buttons
- Radius: 8px
- Ring: Control border (`#7e6f92`) where the ring identifies the control

**Tonal**
- Background: Surface (`#1c1826`)
- Text: Text (`#f2eefa`)
- Padding: 8px 16px 8px 12px
- Radius: 12px
- Hover: Raised surface (`#282136`)

**Primary**
- Background: Violet (`#b397f5`)
- Text: Background (`#121019`)
- Radius: 8–12px
- Focus: Violet outline with an offset to make the outline visible against the page

**Quiet**
- Background: Background (`#121019`)
- Text: Secondary text (`#b9aec9`)
- Padding: 9.6px 16.8px
- Radius: 12px
- Hover: Surface (`#1c1826`)

### Cards & Containers

- Background: Surface (`#1c1826`) or Raised surface (`#282136`) for stronger separation.
- Border: a thin Divider (`#443954`) ring or separator where the content needs it.
- Radius: 8px for standard cards, 16px for featured cards, and up to 32px for hero media.
- Elevation: reserve soft shadows for raised screens and feature media. Use a one-pixel ring for interactive borders and an inset ring for pressed states.

### Inputs & Forms

- Background: Surface (`#1c1826`)
- Text: Text (`#f2eefa`)
- Padding: 1.6px 12px for compact fields
- Border: Control border (`#7e6f92`)
- Focus: visible Violet (`#b397f5`) outline
- Radius: 12px

### Navigation

- Use a sticky top nav with the Surface token and a Divider hairline.
- Set the wordmark to Text and default links to Secondary text. Hover moves link text to Text. Use Violet for the current item or primary action as appropriate.
- Keep the primary action and keyboard focus distinguishable by shape as well as color.

### Image Treatment

- Use product screenshots or organic illustrations that fit the content. Muted violet details can tie an illustration to the surrounding interface.
- Use generous media radii (16–32px) and preserve the aspect ratio of embedded videos.

### Distinctive Components

**Model Comparison Cards**
- Use a three-column card grid on wide screens. Each card contains a model name, description, and capability badges.
- Use Divider (`#443954`) to separate comparable items.

**Organic Illustrations**
- Use hand-drawn visual details in violet and dark neutrals for conceptual sections.

**Section Surfaces**
- Alternate Background and Surface in selected full-width sections to create a reading rhythm.

## 5. Layout Principles

### Spacing System
- Base unit: 8px
- Scale: 3px, 4px, 6px, 8px, 10px, 12px, 16px, 20px, 24px, 30px
- Button padding: asymmetric (0px 12px 0px 8px) or balanced (8px 16px)
- Card internal padding: approximately 24–32px
- Section vertical spacing: generous (estimated 80–120px between major sections)

### Grid & Container
- Max container width: approximately 1200px, centered
- Hero: centered with editorial layout
- Feature sections: single-column or 2–3 column card grids
- Model comparison: clean 3-column grid
- Full-width dark sections breaking the container for emphasis

### Whitespace Philosophy
- **Editorial pacing**: Each section breathes like a magazine spread — generous top/bottom margins create natural reading pauses.
- **Serif-driven rhythm**: The serif headings establish a literary cadence that demands more whitespace than sans-serif designs.
- **Content islands**: Alternate dark surface levels between selected sections to group each message.

### Border Radius Scale
- Sharp (4px): Minimal inline elements
- Subtly rounded (6–7.5px): Small buttons, secondary interactive elements
- Comfortably rounded (8–8.5px): Standard buttons, cards, containers
- Generously rounded (12px): Primary buttons, input fields, nav elements
- Very rounded (16px): Featured containers, video players, tab lists
- Highly rounded (24px): Tag-like elements, highlighted containers
- Maximum rounded (32px): Hero containers, embedded media, large cards

## 6. Depth & Elevation

| Level | Treatment | Use |
| --- | --- | --- |
| Flat (Level 0) | Background (`#121019`) | Page canvas, inline content |
| Contained (Level 1) | Surface (`#1c1826`) with a 1px Divider where needed | Standard cards, sections |
| Ring (Level 2) | 1px Control border for a functional outline, Violet for visible focus | Fields, interactive cards, buttons |
| Raised (Level 3) | Raised surface (`#282136`) and a soft dark shadow where needed | Elevated feature cards, product screenshots |
| Inset (Level 4) | 1px inset ring | Active and pressed states |

## 7. Design Checks

- Use the dark surface tokens and reserve Violet for emphasis. Pair status colors with an icon or label.
- Use rings, surface steps, and spacing to define groups and interactive states.
- Keep the editorial type hierarchy and generous body line height. Apply the project font families from `AGENTS.md`.
- Use restrained radii based on the component scale and keep illustrations tied to the product's content.

## 8. Responsive Behavior

### Breakpoints
| Name | Width | Key Changes |
|------|-------|-------------|
| Small Mobile | <479px | Minimum layout, stacked everything, compact typography |
| Mobile | 479–640px | Single column, hamburger nav, reduced heading sizes |
| Large Mobile | 640–767px | Slightly wider content area |
| Tablet | 768–991px | 2-column grids begin, condensed nav |
| Desktop | 992px+ | Full multi-column layout, expanded nav, maximum hero typography (64px) |

### Touch Targets
- Buttons use generous padding (8–16px vertical minimum)
- Navigation links adequately spaced for thumb navigation
- Card surfaces serve as large touch targets
- Minimum recommended: 44x44px

### Collapsing Strategy
- **Navigation**: Full horizontal nav collapses to hamburger on mobile
- **Feature sections**: Multi-column → stacked single column
- **Hero text**: 64px → 36px → ~25px progressive scaling
- **Model cards**: 3-column → stacked vertical
- **Section padding**: Reduces proportionally but maintains editorial rhythm
- **Illustrations**: Scale proportionally, maintain aspect ratios

### Image Behavior
- Product screenshots scale proportionally within rounded containers
- Illustrations maintain quality at all sizes
- Video embeds maintain 16:9 aspect ratio with rounded corners
- No art direction changes between breakpoints

## 9. Agent Prompt Guide

### Component Prompts

- "Build a hero on Background (`#121019`) with a 64px Poppins headline, Lora supporting text, and a Violet (`#b397f5`) CTA with a dark label and 12px radius."
- "Design a feature card on Surface (`#1c1826`) with a Divider (`#443954`) hairline and an 8px radius. Set the title in 25px Poppins and the description in 16px Lora."
- "Create a secondary button on Raised surface (`#282136`) with Text (`#f2eefa`), an 8px radius, and 8px 16px padding. Add a visible Violet focus outline."
- "Design a model comparison grid with three dark cards. Use Secondary text (`#b9aec9`) for supporting descriptions and a Divider for row separation."

### Iteration Guide

1. Focus on one component at a time.
2. Specify the surface, text, and accent roles from the palette.
3. Use the type hierarchy and component proportions in this guide.
4. Check focus and contrast on the component's actual background.
