package org.totschnig.myexpenses.designsystem

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import org.totschnig.myexpenses.designsystem.theme.DesignSystemTheme
import org.totschnig.myexpenses.designsystem.theme.LocalSemanticColors

/**
 * All building blocks on one page, to check how they look together. The charts have their own
 * previews in `:charts`.
 */
@Preview(name = "Light", showBackground = true, heightDp = 2600)
@Preview(
    name = "Dark",
    showBackground = true,
    heightDp = 2600,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun Showcase() {
    DesignSystemTheme {
        DetailScaffold(onBack = {}, title = "Design system") {
            PageTopBar(onBack = null, title = "Page without back", actions = {
                TopBarAction(Icons.Default.Search, contentDescription = "Action", onClick = {})
                BadgedTopBarAction(
                    Icons.Default.Search,
                    contentDescription = "With news",
                    count = 3,
                    onClick = {}
                )
                BadgedTopBarAction(
                    Icons.Default.Search,
                    contentDescription = "Calm",
                    count = 12,
                    onClick = {},
                    isAlert = false
                )
            })
            Banner(
                title = "Banner",
                messages = listOf("Asks for a decision or tells about something new"),
                actions = {
                    TextButton(onClick = {}) { Text("No") }
                    Button(onClick = {}, modifier = Modifier.padding(start = 8.dp)) { Text("Yes") }
                }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabelChip(text = "Insurance", placeholder = "Category", onClick = {})
                LabelChip(
                    text = null,
                    placeholder = "Category",
                    onClick = {},
                    modifier = Modifier.padding(start = 8.dp)
                )
                TextBadge("Badge", Modifier.padding(start = 8.dp))
                TextBadge(
                    "Suggestion",
                    Modifier.padding(start = 8.dp),
                    style = BadgeStyle.Suggestion
                )
                TextBadge("Group", Modifier.padding(start = 8.dp), style = BadgeStyle.Outlined)
                TextBadge("Missing", Modifier.padding(start = 8.dp), style = BadgeStyle.Missing)
                Dot(Modifier.padding(start = 8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                ToggleChip(text = "On", selected = true, onClick = {})
                ToggleChip(text = "Off", selected = false, onClick = {
                }, modifier = Modifier.padding(start = 8.dp))
                TextBadge(
                    "With icon",
                    Modifier.padding(start = 8.dp),
                    style = BadgeStyle.Outlined,
                    icon = Icons.Outlined.Workspaces
                )
            }
            DetailCard {
                Column(
                    Modifier.padding(Spacing.content),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChipRow("Chip row") {
                        LabelChip(text = "With icon", placeholder = "", onClick = {
                        }, icon = Icons.Outlined.Folder)
                    }
                    ChipRow(
                        "With hint",
                        hint = "Explains the chips, shown after tapping the label"
                    ) {
                        ToggleChip(text = "On", selected = true, onClick = {})
                        ToggleChip(text = "Off", selected = false, onClick = {})
                    }
                    ChoiceChips(
                        options = listOf("Choice", "Chips", "Pick one", "Wrap into lines"),
                        selected = "Chips",
                        label = { it },
                        onSelect = {}
                    )
                }
            }
            var isExpanded by remember { mutableStateOf(false) }
            ExpandableCard(isExpanded, { isExpanded = it }, summary = {
                Text("Expandable card", style = MaterialTheme.typography.titleMedium)
                Text("Summary, tap for the details", style = MaterialTheme.typography.bodyMedium)
            }) {
                InfoRow("Detail", "Value", isFirst = true)
            }
            MenuFab(
                label = "Create",
                icon = Icons.Outlined.Folder,
                menuLabel = "Choose",
                closeLabel = "Close",
                items = listOf(FabMenuItem("Kind", Icons.Outlined.Info) {}),
                modifier = Modifier.align(Alignment.End)
            )
            InviteCard(
                icon = Icons.Outlined.Info,
                title = "Invite",
                text = "Something optional to start, can be closed",
                onClick = {},
                onDismiss = {},
                dismissLabel = "Close"
            )
            InviteCard(
                icon = Icons.Outlined.Checklist,
                title = "Invite with progress",
                text = "A guide that was started, 2 steps left",
                onClick = {},
                onDismiss = {},
                dismissLabel = "Close",
                progress = 0.4f
            )
            InviteCard(
                icon = Icons.Outlined.Info,
                title = "Information",
                text = "Only tells, nothing to open",
                onClick = null,
                onDismiss = {},
                dismissLabel = "Close"
            )
            InfoBox(
                title = "Info box",
                points = listOf(
                    InfoPoint(
                        "Tells what is missing, goes away by itself",
                        actionLabel = "What helps"
                    ) {
                    },
                    InfoPoint("A point without action")
                )
            )
            HintCard(
                "Short hint the user can close for good",
                dismissLabel = "Close",
                onDismiss = {}
            )
            GroupTitle("Group with menu", action = {
                MenuButton(
                    listOf(
                        MenuEntry("Entry", Icons.Outlined.Folder) {
                        }
                    ),
                    contentDescription = "More"
                )
            })
            ActionChipRow {
                ActionChip("Rare action", Icons.Outlined.Folder, onClick = {})
                ActionChip("Another one", Icons.Outlined.Info, onClick = {})
            }
            SelectionBar("2 rows chosen", actionLabel = "Combine", onAction = {}, onCancel = {})
            SectionTitle("Rows")
            DetailCard {
                InfoRow("Info", "Value", isFirst = true)
                InfoRow("Changeable", "Tap to change", onClick = {})
                InfoRow("With a line below", "12,00 €", supportingText = "How it comes about")
                HintRow(
                    "Warning about a consequence, e.g. no longer matching the bank",
                    isWarning = true
                )
                EditableRow("Editable", "Value", onClick = {})
                EditableRow(
                    "Editable icon",
                    onClick = {}
                ) { IconTile { Icon(Icons.Outlined.Palette, contentDescription = null) } }
                MeterRow(
                    "Meter with own icon",
                    "120 €",
                    used = 0.4f,
                    leadingIcon = { Icon(Icons.Outlined.Folder, contentDescription = null) }
                )
                RemovableRow("Removable", "Value", removeLabel = "Remove", onRemove = {})
                FileRow(
                    "receipt.pdf",
                    preview = null,
                    icon = Icons.Outlined.Description,
                    openLabel = "Open",
                    onClick = {},
                    removeLabel = "Remove",
                    onRemove = {},
                    supportingText = "PDF"
                )
                SwitchRow("Switch", checked = true, onCheckedChange = {
                }, supportingText = "Explanation")
                NavigationRow("Navigation", "Supporting text", onClick = {}, value = "12,00 €")
                NavigationRow("Navigation with news", "Something new behind it", onClick = {
                }, hasNews = true)
                RadioRow(
                    "Radio",
                    selected = true,
                    onClick = {},
                    supportingText = "Supporting text",
                    note = "Note",
                    value = "12,00 €"
                )
                RadioRow("Radio", selected = false, onClick = {
                }, supportingText = "Supporting text", value = "9,99 €")
                SelectableTextRow("Selectable text", selected = null, onClick = {
                }, onLongClick = {})
                SelectableTextRow("Selectable text, choosing several", selected = true, onClick = {
                }, onLongClick = {})
                LinkRow("Link", onClick = {})
                ProgressRow("Progress")
                LoadingRow()
            }
            SectionTitle("Form")
            FormTextField("Text", value = "Typed", onValueChange = {})
            FormTextField(
                "Amount",
                value = "4x",
                onValueChange = {},
                isError = true,
                supportingText = "Not an amount",
                trailing = { Text("€") }
            )
            FormTextField("Long text", value = "", onValueChange = {}, singleLine = false)
            FormPickerField("Picked", value = "Tuesday, 3 November", onClick = {})
            SectionTitle("Settings")
            AutocompleteField(
                label = "Autocomplete",
                selected = "Euro (EUR)",
                options = listOf("Euro (EUR)", "US Dollar (USD)", "Swiss Franc (CHF)"),
                optionLabel = { it },
                onSelect = {}
            )
            SearchField(query = "", onQueryChange = {
            }, placeholder = "Search", clearLabel = "Clear")
            IconNavigationRow(
                Icons.Outlined.Palette,
                "Icon navigation",
                onClick = {},
                supportingText = "Lists what can be found there"
            )
            IconNavigationRow(Icons.Outlined.Info, "Single line", onClick = {})
            DetailCard {
                ValueRow("Value", "Current value", onClick = {}, isFirst = true)
                ValueRow("Action without value", null, onClick = {})
                SwitchRow("Turns others off", checked = false, onCheckedChange = {})
                SwitchRow("Disabled switch", checked = true, onCheckedChange = {}, enabled = false)
                ValueRow("Disabled value", "Current value", onClick = {}, enabled = false)
                SliderRow("Slider", 80f, onValueChange = {
                }, valueRange = 0f..100f, valueText = { "${it.toInt()} %" })
                SliderRow(
                    "Slider with steps and preview",
                    1f,
                    onValueChange = {
                    },
                    valueRange = 0f..3f,
                    steps = 2,
                    valueText = { "+${it.toInt() * 10} %" },
                    preview = { Text("Sample text", fontSize = 16.sp * (1 + it / 10)) }
                )
                HintRow("Hint explaining something within a card")
                PendingRow("Pending", "Not possible yet, and what it still needs")
                var isHighlighted by remember { mutableStateOf(true) }
                Highlighted(isHighlighted, onShown = { isHighlighted = false }) {
                    ValueRow("Highlighted", "Tap to light up again", onClick = {
                        isHighlighted =
                            true
                    })
                }
            }
            DetailCard {
                val photo = remember {
                    ImageBitmap(300, 900).also { bitmap ->
                        Canvas(bitmap).drawRect(
                            Rect(0f, 0f, 300f, 900f),
                            Paint().apply {
                                color =
                                    Color.LightGray
                            }
                        )
                    }
                }
                MarkedPhoto(
                    bitmap = photo,
                    marks = listOf(
                        PhotoMark(Rect(20f, 400f, 280f, 440f), Color.Gray, 1.dp),
                        PhotoMark(
                            Rect(20f, 460f, 280f, 500f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                            filled = true
                        )
                    ),
                    collapsedHeight = 120.dp,
                    focus = Rect(20f, 460f, 280f, 500f)
                )
            }
            DetailCard {
                ReceiptTable(
                    title = "Shop",
                    itemHeader = "Item",
                    amountHeader = "Price",
                    lines = listOf(
                        ReceiptLine("Item", "1,79 €"),
                        ReceiptLine("Item with details", "1,78 €", details = "2 × 0,89 €")
                    ),
                    totalLabel = "Total",
                    total = "3,57 €",
                    collapsedLines = 1,
                    showAllLabel = "Show all 2 items"
                )
            }
            DetailCard {
                EditableItemRow(
                    "Editable item",
                    "2,29 €",
                    removeLabel = "Remove",
                    onClick = {},
                    onRemove = {},
                    isFirst = true
                )
                EditableItemRow(
                    "Item with details",
                    "1,77 €",
                    removeLabel = "Remove",
                    onClick = {},
                    onRemove = {},
                    supportingText = "3 × 0,59 €"
                )
                EditableItemRow(
                    "Item with badge",
                    "0,99 €",
                    removeLabel = "Remove",
                    onClick = {},
                    onRemove = {},
                    badge = "Group"
                )
                EditableItemRow(
                    "Item with missing badge",
                    "0,59 €",
                    removeLabel = "Remove",
                    onClick = {
                    },
                    onRemove = {},
                    badge = "Missing",
                    badgeStyle = BadgeStyle.Missing
                )
            }
            DetailCard {
                ActionItemRow(
                    "Item with actions",
                    "−850,00 €",
                    actionsLabel = "Actions",
                    onClick = {},
                    onActions = {},
                    supportingText = "Rent · Giro",
                    isFirst = true
                )
                ActionItemRow(
                    "Item with badge",
                    "−4,50 €",
                    actionsLabel = "Actions",
                    onClick = {
                    },
                    onActions = {},
                    badge = "Saves at once"
                )
            }
            DetailCard {
                ShareRow("Share", "62,40 € · 58 %", share = 0.58f, isFirst = true)
                ShareRow("Smaller share", "31,20 € · 29 %", share = 0.29f)
                ShareRow("Rest", "13,90 € · 13 %", share = 0.13f, isMuted = true, onClick = {})
            }
            DetailCard {
                MeterRow(
                    "Meter",
                    "80 € left",
                    used = 0.6f,
                    isFirst = true,
                    supportingText = "of 200 €",
                    onClick = {}
                )
                MeterRow(
                    "Committed and projected",
                    "15 € left",
                    used = 0.4f,
                    committed = 0.5f,
                    projected = 0.95f,
                    supportingText = "of 150 € · 35 € still due"
                )
                MeterRow("Overspent", "20 € over", used = 1.2f, supportingText = "of 100 €")
            }
            SectionTitle("Group")
            for (index in 0 until 3) {
                GroupItem(GroupPosition.of(index, 3)) {
                    Text("Item ${index + 1}", Modifier.padding(Spacing.content))
                }
            }
            SectionTitle("Semantic colors")
            DetailCard {
                val colors = LocalSemanticColors.current
                InfoRow("Income", "+12,00 €", isFirst = true, valueColor = colors.income)
                InfoRow("Expense", "−12,00 €", valueColor = colors.expense)
                InfoRow("Transfer", "12,00 €", valueColor = colors.transfer)
            }
            SectionTitle("Period switcher")
            DetailCard {
                PeriodSwitcher("October 2026", onPrevious = {}, onNext = null, "Earlier", "Later")
            }
            SectionTitle("Key figures")
            DetailCard {
                KeyFigures(
                    listOf(
                        KeyFigure("Earned", "32,400 €"),
                        KeyFigure("Spent", "29,100 €"),
                        KeyFigure("Left", "3,300 €")
                    )
                )
            }
            SectionTitle("Overview")
            OverviewCard("Overview card", onClick = {}) {
                Text("Content of a card of the overview")
            }
            OverviewCard("With action", actionLabel = "Show all") {
                Text("A link next to the title")
            }
            OverviewCard("Loading") {
                LoadingBlock(Modifier.fillMaxWidth(0.7f))
                LoadingBlock(Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            GroupTitle("Group title", action = {
                IconButton(onClick = {}) { Icon(Icons.Default.Add, contentDescription = null) }
            })
            HighlightCard { Text("Highlight card") }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile { Icon(Icons.Default.Search, contentDescription = null) }
                IconTile(
                    Modifier.padding(start = 8.dp),
                    isLarge = true
                ) { Icon(Icons.Default.Search, contentDescription = null) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                listOf("REWE", "Stadtwerke", "Netflix", "Bäckerei").forEach {
                    PayeeTile(it, logo = null, Modifier.padding(end = 8.dp)) {}
                }
                PayeeTile(null, logo = null, Modifier.padding(end = 8.dp)) {
                    Icon(Icons.Default.Search, contentDescription = null)
                }
                PayeeTile("REWE", logo = null, Modifier.padding(end = 16.dp), isLarge = true) {}
                EditableTile(onClick = {
                }, onClickLabel = "Change", background = MaterialTheme.colorScheme.surface) {
                    PayeeTile("REWE", logo = null, isLarge = true) {}
                }
            }
            ActionCard(
                icon = Icons.Default.Search,
                title = "Action card",
                text = "Asks to start something within a page",
                confirmLabel = "Add",
                onConfirm = {},
                confirmIcon = Icons.Default.Add
            )
            EmptyState(
                "Nothing here",
                hint = "Shown instead of an empty list",
                modifier = Modifier.size(320.dp, 160.dp)
            )
            PromptCard(
                icon = Icons.Default.Search,
                title = "Prompt card",
                text = "Asks the user to start something",
                confirmLabel = "Start",
                onConfirm = {},
                dismissLabel = "Not now",
                modifier = Modifier.height(360.dp)
            )
        }
    }
}

@Preview(name = "Form dialog", showBackground = true)
@Composable
private fun FormDialogShowcase() {
    DesignSystemTheme {
        FormDialog(title = "Form dialog", onConfirm = {
        }, onDismiss = {}, intro = "What the values mean") {
            OutlinedTextField(value = "Name", onValueChange = {}, label = { Text("Field") })
            OutlinedTextField(value = "2,29", onValueChange = {}, label = { Text("Amount") })
            DestructiveTextButton("Remove", onClick = {}, icon = Icons.Default.Delete)
        }
    }
}

@Preview(name = "Text dialog", showBackground = true)
@Composable
private fun TextDialogShowcase() {
    DesignSystemTheme {
        TextDialog(
            title = "Text dialog",
            initialText = "dd.MM.yyyy",
            onConfirm = {},
            onDismiss = {},
            supportingText = "What the text is used for"
        )
    }
}

@Preview(name = "Text dialog with preview", showBackground = true)
@Composable
private fun TextDialogPreviewShowcase() {
    DesignSystemTheme {
        TextDialog(
            title = "Own format",
            initialText = "dd.MM.yyyy",
            onConfirm = {},
            onDismiss = {},
            intro = "d = day, M = month, y = year",
            preview = { "Example: 11.10.2026" },
            error = { if ('d' in it) null else "The day is missing" }
        )
    }
}

@Preview(name = "Time dialog", showBackground = true, heightDp = 640)
@Composable
private fun TimeDialogShowcase() {
    DesignSystemTheme {
        TimeDialog(title = "Time dialog", hour = 3, minute = 30, onConfirm = { _, _ ->
        }, onDismiss = {})
    }
}

@Preview(name = "Date dialog", showBackground = true)
@Composable
private fun DateDialogShowcase() {
    DesignSystemTheme {
        DateDialog(
            initial = LocalDate.of(2026, 12, 24),
            onConfirm = {},
            onDismiss = {},
            onClear = {},
            clearLabel = "No date"
        )
    }
}

@Preview(name = "Form dialog with proposal", showBackground = true)
@Composable
private fun FormDialogProposalShowcase() {
    DesignSystemTheme {
        FormDialog(
            title = "Product type 1 of 3",
            onConfirm = {},
            onDismiss = {},
            confirmLabel = "Apply",
            dismissLabel = "Done",
            secondaryLabel = "Skip",
            onSecondary = {}
        ) {
            Text("OATLY HAFER BARISTA", style = MaterialTheme.typography.titleMedium)
            ChoiceChips(
                options = listOf("Dairy", "Drinks", "Pantry"),
                selected = "Drinks",
                label = { it },
                onSelect = {}
            )
        }
    }
}

private val sheetOptions = listOf(
    "Holiday", "Dog", "Renovation", "Garden", "Car", "Wedding", "Bike", "Christmas", "Birthday",
    "Moving"
)

/** The content of a [MultiChoiceSheet] as it comes up from the bottom, with a search for the long list */
@Preview(name = "Multi choice sheet", showBackground = true, heightDp = 720)
@Preview(
    name = "Multi choice sheet, dark",
    showBackground = true,
    heightDp = 720,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun MultiChoiceSheetShowcase() {
    DesignSystemTheme {
        Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) {
            SheetBody(
                actions = {
                    TextButton(onClick = {}) { Text("Cancel") }
                    Button(onClick = {}) { Text("OK") }
                },
                scrollable = false
            ) {
                MultiChoiceContent(
                    options = sheetOptions,
                    selected = setOf("Dog", "Garden"),
                    onToggle = {},
                    label = { it },
                    supportingText = { if (it == "Holiday") "Trip" else null },
                    intro = "More than eight options can be searched"
                )
            }
        }
    }
}

@Preview(name = "Form sheet", showBackground = true)
@Composable
private fun FormSheetShowcase() {
    DesignSystemTheme {
        Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) {
            SheetBody(
                actions = {
                    TextButton(onClick = {}) { Text("Done") }
                    TextButton(onClick = {}) { Text("Skip") }
                    Button(onClick = {}) { Text("Apply") }
                },
                scrollable = false
            ) {
                Column(
                    Modifier.padding(horizontal = Spacing.screen, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("OATLY HAFER BARISTA", style = MaterialTheme.typography.titleMedium)
                    ChoiceChips(
                        options = listOf("Dairy", "Drinks", "Pantry"),
                        selected = "Drinks",
                        label = { it },
                        onSelect = {}
                    )
                }
            }
        }
    }
}

/** A sheet from the end in a wide window, e.g. a tablet or a phone in landscape */
@Preview(name = "Side sheet, wide", showBackground = true, widthDp = 840, heightDp = 480)
@Preview(
    name = "Side sheet, wide, dark",
    showBackground = true,
    widthDp = 840,
    heightDp = 480,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun SideSheetShowcase() {
    DesignSystemTheme {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
            )
            SideSheetPanel(title = "Side sheet", onClose = {
            }, modifier = Modifier.align(Alignment.CenterEnd)) {
                SheetBody(
                    actions = { Button(onClick = {}) { Text("Apply") } },
                    scrollable = true
                ) {
                    sheetOptions.take(5).forEach {
                        OptionRow(it, selected = it == "Dog", onClick = {})
                    }
                }
            }
        }
    }
}

/** The content of an [ActionSheet]: actions with icons, one opens a second level */
@Preview(name = "Action sheet", showBackground = true)
@Preview(
    name = "Action sheet, dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ActionSheetShowcase() {
    DesignSystemTheme {
        Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) {
            ActionSheetContent(
                actions = listOf(
                    SheetAction("Edit", icon = { rememberVectorPainter(Icons.Default.Edit) }),
                    SheetAction(
                        "Copy to",
                        icon = { rememberVectorPainter(Icons.Outlined.Folder) },
                        subActions = listOf(SheetAction("Checking"), SheetAction("Savings"))
                    ),
                    SheetAction(
                        "Delete",
                        icon = { rememberVectorPainter(Icons.Default.Delete) },
                        tint = MaterialTheme.colorScheme.error
                    )
                ),
                title = "Rewe · −23,40 €",
                onDismiss = {}
            )
        }
    }
}

@Preview(name = "Single choice dialog", showBackground = true)
@Composable
private fun SingleChoiceDialogShowcase() {
    DesignSystemTheme {
        SingleChoiceDialog(
            title = "Single choice dialog",
            options = listOf("Automatic", "Insurance", "Own category"),
            selected = "Insurance",
            label = { it },
            onSelect = {},
            onDismiss = {},
            intro = "Picking one closes the dialog",
            trailing = {
                if (it == "Own category") {
                    IconButton(onClick = {}) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                    }
                }
            },
            footer = { DialogActionRow(Icons.Default.Add, "New option", onClick = {}) }
        )
    }
}

@Preview(name = "Pick dialog", showBackground = true)
@Composable
private fun PickDialogShowcase() {
    DesignSystemTheme {
        PickDialog(
            title = "Pick dialog",
            options = listOf("Netflix" to "12,99 €", "Spotify" to "10,99 €"),
            label = { it.first },
            onSelect = {},
            onDismiss = {},
            intro = "Picks one to act on",
            supportingText = { "Monthly" },
            value = { it.second }
        )
    }
}

@Preview(name = "Icon picker", showBackground = true, heightDp = 640)
@Preview(
    name = "Icon picker, dark",
    showBackground = true,
    heightDp = 640,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun IconPickerShowcase() {
    val icons = mapOf(
        "folder" to Icons.Outlined.Folder,
        "info" to Icons.Outlined.Info,
        "groups" to Icons.Outlined.Workspaces,
        "search" to Icons.Default.Search,
        "edit" to Icons.Default.Edit,
        "add" to Icons.Default.Add
    )
    DesignSystemTheme {
        Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainer)) {
            PageTopBar(onBack = {}, title = "Icon for Fitness")
            IconPicker(
                filters = listOf("Suggested", "Files", "Actions"),
                sections = { _, _ ->
                    listOf(
                        IconSection("Suggested", listOf("groups", "info")),
                        IconSection("Files", listOf("folder", "search")),
                        IconSection("Actions", listOf("edit", "add"))
                    )
                },
                selected = "info",
                onSelect = {},
                label = { it },
                header = {
                    IconPickerOption(
                        "Automatic",
                        "Chosen from the name",
                        isSelected = false,
                        onClick = {}
                    ) {
                        IconTile { Icon(Icons.Outlined.Palette, contentDescription = null) }
                    }
                }
            ) { key -> Icon(icons.getValue(key), contentDescription = null) }
        }
    }
}

@Preview(name = "Search", showBackground = true, heightDp = 640)
@Preview(
    name = "Search dark",
    showBackground = true,
    heightDp = 640,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun SearchShowcase() {
    DesignSystemTheme {
        Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainer)) {
            SearchTopBar(
                query = "Rewe",
                onQueryChange = {},
                placeholder = "Search transactions",
                onClose = {},
                closeLabel = "Close",
                clearLabel = "Clear"
            )
            SearchFilterRow {
                SearchFilterChip("Period", value = "October 2026", onClick = {
                }, icon = Icons.Outlined.Info)
                SearchFilterChip("Category", value = null, onClick = {
                }, icon = Icons.Outlined.Folder)
                SearchFilterChip("Amount", value = null, onClick = {})
            }
            SearchResultRow("23 transactions · −412,30 €", actionLabel = "Reset", onAction = {})
            SectionTitle("Content of a filter sheet")
            OptionRow("Groceries", selected = true, onClick = {}, leading = {
                IconTile { Icon(Icons.Outlined.Folder, contentDescription = null) }
            })
            OptionRow("Bakery", selected = false, onClick = {}, depth = 1)
            OptionRow(
                "This month",
                selected = true,
                onClick = {},
                isMultiple = false,
                supportingText = "1 – 31 October"
            )
            SwitchRow("Exclude these", checked = false, onCheckedChange = {}, isFirst = true)
        }
    }
}

@Preview(name = "Intro page", showBackground = true, heightDp = 800)
@Preview(
    name = "Intro page, dark",
    showBackground = true,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Preview(name = "Intro page, wide", showBackground = true, widthDp = 840, heightDp = 480)
@Composable
private fun IntroPageShowcase() {
    DesignSystemTheme {
        Column {
            StepIndicator(
                count = 4,
                current = 1,
                description = "Step 2 of 4",
                modifier = Modifier.padding(Spacing.screen)
            )
            IntroPage(
                title = "Intro page",
                text = "Introduces something, e.g. a step of the first start",
                modifier = Modifier.weight(1f),
                hero = { HeroIllustration(R.drawable.illustration_welcome) }
            ) {
                FeatureRow(Icons.Outlined.Info, "Feature row", "One thing that is offered")
                ChoiceCard(
                    Icons.Outlined.Folder,
                    "Choice card",
                    "One way to go on",
                    selected = true,
                    onClick = {}
                ) {
                    Text("Details while picked")
                    Column(
                        Modifier.padding(top = 8.dp).selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChoiceOption(
                            Icons.Outlined.Info,
                            "Choice option",
                            "Picked inside the card",
                            selected = true,
                            onClick = {}
                        )
                        ChoiceOption(
                            Icons.Outlined.Workspaces,
                            "Other option",
                            "Also inside",
                            selected = false,
                            onClick = {}
                        )
                    }
                }
                ChoiceCard(
                    Icons.Outlined.Palette,
                    "Other choice",
                    "Another way",
                    selected = false,
                    onClick = {},
                    modifier = Modifier.padding(top = 8.dp)
                )
                DetailCard {
                    SwitchRow(
                        "Consent",
                        checked = false,
                        onCheckedChange = {},
                        supportingText = "Off until agreed",
                        isFirst = true
                    )
                }
            }
            IntroBottomBar(nextLabel = "Next", onNext = {}, skipLabel = "Skip")
        }
    }
}

@Preview(name = "Illustrations", showBackground = true, widthDp = 480)
@Preview(
    name = "Illustrations, dark",
    showBackground = true,
    widthDp = 480,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun IllustrationShowcase() {
    DesignSystemTheme {
        FlowRow(
            Modifier.padding(Spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(Spacing.content)
        ) {
            listOf(
                R.drawable.illustration_welcome,
                R.drawable.illustration_privacy,
                R.drawable.illustration_start,
                R.drawable.illustration_account,
                R.drawable.illustration_done
            ).forEach { HeroIllustration(it, maxHeight = 120.dp) }
        }
    }
}

@Preview(name = "Guide", showBackground = true, heightDp = 900)
@Preview(
    name = "Guide, dark",
    showBackground = true,
    heightDp = 900,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun GuideShowcase() {
    DesignSystemTheme {
        Column(
            Modifier.padding(horizontal = Spacing.screen),
            verticalArrangement = Arrangement.spacedBy(Spacing.content)
        ) {
            GuideProgressHeader(
                title = "Guide progress header",
                value = "62 %",
                progress = 0.62f,
                target = 0.8f,
                supportingText = "About 3 min. left · mark at the target"
            )
            GuideProgressHeader(
                title = "Target reached",
                value = "84 %",
                progress = 0.84f,
                target = 0.8f
            )
            DetailCard {
                GuideStepRow(
                    1,
                    "Done step",
                    "Gone through to the end",
                    GuideStepStatus.DONE,
                    isFirst = true,
                    statusLabel = "Done"
                )
                GuideStepRow(
                    2,
                    "Current step",
                    "23 decisions · about 3 min.",
                    GuideStepStatus.CURRENT,
                    onClick = {}
                )
                GuideStepRow(
                    3,
                    "Open step",
                    "5 decisions · about 1 min.",
                    GuideStepStatus.OPEN,
                    onClick = {}
                )
                GuideStepRow(
                    4,
                    "Skipped step",
                    "Can still be done",
                    GuideStepStatus.SKIPPED,
                    statusLabel = "Skipped",
                    onClick = {}
                )
            }
            DecisionCard(
                title = "Decision card",
                value = "1.240 €",
                supportingText = "12 transactions since March",
                leading = { PayeeTile("Decision card", logo = null) {} },
                content = {
                    EntryPreview(
                        listOf(
                            PreviewEntry(
                                "12.11.",
                                "Entry preview, e.g. the purpose from the bank: SEPA-Lastschrift " +
                                    "Ihr Einkauf bei Beispiel GmbH, Mandatsreferenz 4711",
                                "89,90 €"
                            ),
                            PreviewEntry("28.10.", null, "12,00 €"),
                            PreviewEntry("03.10.", "Einkauf bei Beispiel GmbH", "240,00 €")
                        ),
                        moreLabel = "Show all 12 transactions"
                    )
                    ChipRow("Suggestion") {
                        LabelChip(text = "Groceries", placeholder = "Category", onClick = {})
                    }
                },
                actions = {
                    TextButton(onClick = {}) { Text("Don't know") }
                    Button(onClick = {}) { Text("Choose") }
                }
            )
            LastDecisionRow("Last decision row: REWE → Groceries", "Change", onAction = {})
            var answer by remember { mutableStateOf("One category") }
            SegmentedChoice(
                options = listOf("One category", "Different", "Don't know"),
                selected = answer,
                onSelect = { answer = it },
                label = { it },
                title = "Segmented choice"
            ) { selected ->
                if (selected == "One category") {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        FormPickerField(
                            label = "Category",
                            value = "Groceries",
                            onClick = {},
                            supportingText = "Suggestion"
                        )
                        FormPickerField(
                            label = "Category",
                            value = "",
                            onClick = {},
                            placeholder = "Choose category"
                        )
                        Highlighted(trigger = 0) {
                            FormPickerField(
                                label = "Category",
                                value = "",
                                onClick = {},
                                placeholder = "Choose category",
                                supportingText = "Missing, highlighted on Next",
                                isError = true
                            )
                        }
                    }
                } else {
                    Text("The part of \"$selected\"", style = MaterialTheme.typography.bodyMedium)
                }
            }
            ProsAndCons(
                pros = listOf("Pros and cons: no effort"),
                cons = listOf("You don't see what you spend the cash on")
            )
            SelectionBar("1 chosen", actionLabel = "Choose category", onAction = {}, onCancel = {})
            DetailCard {
                SelectableEntryRow(
                    PreviewEntry(
                        "12.11.",
                        "Selectable entry row: Bargeldauszahlung GAA 4711",
                        "200,00 €"
                    ),
                    selected = true,
                    onToggle = {},
                    isFirst = true
                )
                SelectableEntryRow(
                    PreviewEntry("03.11.", "Umbuchung auf Tagesgeld", "500,00 €"),
                    selected = false,
                    onToggle = {}
                )
                SelectableEntryRow(
                    PreviewEntry("28.10.", null, "4,90 €"),
                    selected = false,
                    onToggle = {}
                )
            }
        }
    }
}
