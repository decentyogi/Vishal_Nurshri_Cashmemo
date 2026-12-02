# UI Typography & Label Style Guide

All user-facing UI labels across screens, components, dialogs, bottom sheets, ViewModels, `strings.xml`, and display enums follow **All-Words Title Case**.

## Rule

Capitalize the **first letter of every word**, including short function words (`And`, `Or`, `To`, `Of`, `In`, `On`, `For`, `With`, `From`, `When`, `By`, `At`, `As`, `No`, `All`) and **every segment of hyphenated words** (`Auto-Sync`, `To-Do`, `Walk-In`, `Offline-First`).

### Preserve Case For Acronyms & Brand Names

Keep recognized uppercase acronyms and proper brand names in their standard form:
- `AI`, `UPI`, `QR`, `GST`, `GSTIN`, `CSV`, `JSON`, `PDF`, `JPEG`, `URL`, `API`
- `Gemini`, `Firebase`, `WhatsApp`, `Google Play Protect`

### Examples

- `"Shop & Bill"`
- `"AI Scanning"`
- `"Web Sync"`
- `"Push To Web"`
- `"Pull From Web"`
- `"Sync Both Ways"`
- `"Auto-Sync Bills When Saving"`
- `"Backup & Restore"`
- `"App Updates"`
- `"Default (System)"`
- `"Appearance, Shop, AI Scanning, Sync And Backup"`

## Where Title Case Applies

- Screen titles and section-name subtitle summaries
- Expandable card and section headers
- Switch rows, list rows, and setting item titles
- Tab labels and bottom navigation bar labels
- Filter chips, badge/pill labels, and KPI/stat labels
- Button labels and overflow menu items
- Dialog and bottom-sheet titles
- Text-field labels
- Accessibility action descriptions (`"Show Filters"`, `"Hide Filters"`, `"Syncing"`, `"Synced"`)
- Enum `.label` display properties (`AppDestination`, `MemoFilter`, `OrderFilter`, `TodoFilter`, `TodoPriority`, sort orders, etc.)

## Exclusions (Do Not Title-Case)

1. **Full sentences**: explanatory notes (`"Applies to this app only."`), helper descriptions, input hints/placeholders, snackbar/toast messages, error messages, dialog body text, and empty-state messages.
2. **User-entered data**: customer names, plant names, addresses, notes, and shop details.
3. **Numbers, formatted amounts, dates, and units**: `kg`, `pcs`, `₹`, dates (`dd/MM/yyyy`), percentages (`NN%`).
4. **Non-Latin scripts**: Hindi / Devanagari text.
5. **Printed / exported cash memos**: anything rendered by `BillDocumentRenderer`.
