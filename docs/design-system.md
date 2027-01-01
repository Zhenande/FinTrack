# Design system

## Current reusable UI

- ui/theme/FinTheme.kt defines light/dark Material 3 color schemes, three semantic colors, and language selection.
- ui/components/FinanceComponents.kt provides FinanceIcon, MoneyText, SummaryCard, ChoiceField, EmptyMessage, category labels, and icon mapping.
- ui/components/AmountTextField.kt and CalculatorKeyboard.kt provide inline grouping, the shared calculator keypad, and the scrollable form layout. Amount fields show the configured VND symbol or code. Supporting text is reserved for validation errors.
- ui/components/AppDropdown.kt provides the shared option rows used by selection dropdowns and action menus. ChoiceField and WalletSelector delegate to it.
- ui/components/PeriodPicker.kt provides DateRange, date buttons, a period picker, and its saver.

These components are the first place to look for reuse. There is currently no general AppButton, AppDialog, AppScaffold, AppTopBar, or AppBottomSheet; create one only after a concrete repeated need appears.

## Tokens and visual consistency

Current shared tokens are in FinTheme: Material 3 colors plus BrandGreen, ExpenseRed, and TransferBlue. MaterialTheme typography and shape defaults are used, while spacing, border widths, and some shapes are local numeric dp values. A future design-system slice may centralize repeated spacing, shapes, and elevations after inventorying actual usage. Do not change existing screens to introduce tokens in this documentation task.

Use semantic MaterialTheme colors and accessible contrast in light/dark modes. Treat positive/negative color as supporting information with text/sign/label as well. Keep user-facing English and Vietnamese text aligned; new text should move to string resources under an approved localization slice rather than expanding hardcoded strings.

## Component boundaries

A shared component must be independent of wallet/category/transaction entities and accept data plus callbacks. Keep feature-specific cards, rows, and forms in their feature. Prefer composition over many flags. Extract a pattern when repeated behavior is genuinely compatible; do not create every proposed App* component in advance.

AppDropdown opens inline in the Add Transaction details card, where only one list can be open at a time. Elsewhere, selection menus anchor to their triggers and match the trigger width. Anchored menus open downward when room permits and respect window and IME insets. Long menus scroll internally. Both presentations and the Categories action menu share rounded surfaces, row dividers, and optional icon badges. Selection rows also highlight and check the current choice. Generic item types and supplied labels keep it feature-independent.

## Layout conventions

Scaffold owns system and bottom-bar padding. Pass its content padding to screen containers and use inset-aware spacing, rather than fixed absolute positioning. Keep bottom actions reachable with keyboard and large fonts; avoid overlap between navigation, scroll content, and creation actions. Use LazyColumn/LazyRow for large or variable lists with stable IDs. Prefer adaptive width constraints and natural wrapping over screen coordinates. Test compact/expanded windows, portrait/landscape, Vietnamese text, light/dark themes, and increased font sizes before changing shared layouts.

See architecture-audit.md for current duplicated bottom padding and hot-path calculation findings. Follow the installed compose-architecture, compose-composition-core, compose-effects, compose-modifier-system, and compose-quality skills when their specific triggers apply.
