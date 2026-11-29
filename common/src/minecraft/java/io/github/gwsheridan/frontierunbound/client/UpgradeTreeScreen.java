package io.github.gwsheridan.frontierunbound.client;

import com.mojang.brigadier.arguments.StringArgumentType;

import io.github.gwsheridan.frontierunbound.FrontierDashboardPayload;
import io.github.gwsheridan.frontierunbound.FrontierDashboardPayload.UpgradeOption;
import io.github.gwsheridan.frontierunbound.progression.NexusTier;
import io.github.gwsheridan.frontierunbound.progression.UpgradeDefinition;
import io.github.gwsheridan.frontierunbound.progression.UpgradeDefinition.Branch;
import io.github.gwsheridan.frontierunbound.progression.UpgradeDefinition.Status;
import io.github.gwsheridan.frontierunbound.progression.WorldProgress;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;
import static io.github.gwsheridan.frontierunbound.client.NexusScreen.label;

final class UpgradeTreeScreen extends Screen {
    private static final int PAGE_SIZE = 4;
    private final NexusScreen parent;
    private final NexusTier tier;
    private final List<Button> nodes = new ArrayList<>();
    private List<Branch> branches = List.of();
    private List<UpgradeOption> options = List.of();
    private Branch branch;
    private String selected;
    private int page;
    private int left;
    private int top;
    private int panelWidth;
    private int nodeWidth;
    private int footer;
    private boolean compact;
    private Button branchButton;
    private Button previous;
    private Button next;
    private Button purchase;
    private long quotedCost;
    private String pending;
    private int pendingTicks;
    private int flashTicks;
    private String flashNode;
    private boolean unconfirmed;

    UpgradeTreeScreen(NexusScreen parent, NexusTier tier) {
        super(label("tree"));
        this.parent = parent;
        this.tier = tier;
    }

    @Override
    protected void init() {
        compact = width < 320 || height < 209;
        panelWidth = Math.min(392, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(2, (height - (compact ? 116 : 209)) / 2);
        nodeWidth = panelWidth * 2 / 5;
        footer = compact ? Math.min(top + 99, height - 18) : top + 182;
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).definition().id().equals(selected)) {
                page = i / nodesPerPage();
                break;
            }
        }
        branchButton = addRenderableWidget(Button.builder(label("tree"), button -> cycleBranch())
            .bounds(left, top + (compact ? 14 : 24), compact ? panelWidth - 46 : nodeWidth, compact ? 16 : 20).build());
        nodes.clear();
        if (!compact) {
            for (int i = 0; i < PAGE_SIZE; i++) {
                int index = i;
                nodes.add(addRenderableWidget(Button.builder(CommonComponents.EMPTY, button -> select(index))
                    .bounds(left + 10, top + 53 + i * 24, nodeWidth - 10, 20).build()));
            }
        }
        int half = (nodeWidth - 5) / 2;
        if (compact) {
            previous = addRenderableWidget(Button.builder(Component.literal("‹"), button -> turnPage(-1))
                .bounds(left + panelWidth - 42, top + 14, 19, 16).tooltip(Tooltip.create(label("previous"))).build());
            next = addRenderableWidget(Button.builder(Component.literal("›"), button -> turnPage(1))
                .bounds(left + panelWidth - 19, top + 14, 19, 16).tooltip(Tooltip.create(label("next"))).build());
        } else {
            previous = addRenderableWidget(Button.builder(label("previous"), button -> turnPage(-1))
                .bounds(left, top + 152, half, 20).build());
            next = addRenderableWidget(Button.builder(label("next"), button -> turnPage(1))
                .bounds(left + half + 5, top + 152, nodeWidth - half - 5, 20).build());
        }
        int backWidth = compact ? panelWidth / 3 : nodeWidth;
        int buttonHeight = compact ? 16 : 20;
        purchase = addRenderableWidget(Button.builder(label("review"), button -> purchase())
            .bounds(left + backWidth + 8, footer, panelWidth - backWidth - 8, buttonHeight).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
            .bounds(left, footer, backWidth, buttonHeight).build());
        refresh();
    }

    @Override
    public void tick() {
        if (flashTicks > 0) {
            flashTicks--;
        }
        if (pending != null) {
            pendingTicks--;
        }
        refresh();
    }

    private void refresh() {
        if (pending != null) {
            var result = find(pending);
            if (result != null && result.status() == Status.OWNED) {
                flashNode = pending;
                flashTicks = 24;
                pending = null;
            } else if (pendingTicks == 0) {
                pending = null;
                unconfirmed = true;
            }
        }
        var data = FrontierDashboardClient.latest();
        var all = data == null ? List.<UpgradeOption>of() : data.upgrades();
        var activeBranches = all.stream().map(option -> option.definition().branch()).distinct().sorted().toList();
        if (!activeBranches.equals(branches)) {
            branches = activeBranches;
        }
        if (branch == null || !branches.contains(branch)) {
            branch = branches.isEmpty() ? null : branches.getFirst();
            page = 0;
        }
        options = all.stream().filter(option -> option.definition().branch() == branch).toList();
        page = Math.clamp(page, 0, Math.max(0, (options.size() - 1) / nodesPerPage()));
        if (selected == null || options.stream().noneMatch(option -> option.definition().id().equals(selected))) {
            var first = optionAt(0);
            selected = first == null ? null : first.definition().id();
        }
        branchButton.active = branches.size() > 1;
        branchButton.setMessage(branch == null ? label("no_upgrades") : label("branch", branchName(branch)));
        previous.active = page > 0;
        next.active = (page + 1) * nodesPerPage() < options.size();

        for (int i = 0; i < nodes.size(); i++) {
            Button button = nodes.get(i);
            var option = optionAt(i);
            button.visible = option != null;
            button.active = option != null;
            if (option != null) {
                var definition = option.definition();
                var color = definition.id().equals(selected) ? ChatFormatting.GOLD
                    : option.status() == Status.OWNED ? ChatFormatting.GREEN : ChatFormatting.WHITE;
                button.setMessage(Component.literal(font.plainSubstrByWidth(definition.name(), nodeWidth - 18)).withStyle(color));
                button.setTooltip(Tooltip.create(Component.literal(definition.name()).append("\n")
                    .append(label("requires_tier", tierName(definition.tier()))).append("\n")
                    .append(prerequisites(definition))));
            }
        }

        var option = find(selected);
        purchase.active = pending == null && canBuy(option);
        if (!purchase.active || quotedCost != option.definition().price()) {
            quotedCost = 0;
        }
        purchase.setMessage(label(quotedCost == 0 ? "review" : "confirm"));
    }

    private int nodesPerPage() {
        return compact ? 1 : PAGE_SIZE;
    }

    private void cycleBranch() {
        branch = branches.get((branches.indexOf(branch) + 1) % branches.size());
        page = 0;
        selected = null;
        quotedCost = 0;
        unconfirmed = false;
        refresh();
    }

    private void turnPage(int delta) {
        page += delta;
        select(0);
    }

    private void select(int index) {
        var option = optionAt(index);
        if (option != null) {
            selected = option.definition().id();
            quotedCost = 0;
            unconfirmed = false;
            refresh();
        }
    }

    private UpgradeOption optionAt(int index) {
        int absolute = page * nodesPerPage() + index;
        return absolute >= options.size() ? null : options.get(absolute);
    }

    private UpgradeOption find(String id) {
        var data = FrontierDashboardClient.latest();
        if (id != null && data != null) {
            for (var option : data.upgrades()) {
                if (id.equals(option.definition().id())) {
                    return option;
                }
            }
        }
        return null;
    }

    private long balance() {
        var overview = FrontierDashboardClient.overview();
        return overview == null ? 0 : overview.spendable();
    }

    private boolean canBuy(UpgradeOption option) {
        return option != null && option.status() == Status.AVAILABLE && tier.supports(option.definition().tier())
            && balance() >= option.definition().price() && FrontierDashboardClient.hasCommand("upgrade");
    }

    private void purchase() {
        var option = find(selected);
        if (pending != null || !canBuy(option)) {
            return;
        }
        unconfirmed = false;
        var definition = option.definition();
        if (quotedCost == 0) {
            quotedCost = definition.price();
            refresh();
            return;
        }
        if (quotedCost == definition.price()) {
            minecraft.getConnection().sendCommand("frontier upgrade " + StringArgumentType.escapeIfRequired(definition.id())
                + " " + quotedCost);
            pending = definition.id();
            pendingTicks = 60;
        }
        refresh();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.fill(0, 0, width, height, NexusScreen.BACKGROUND);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        if (width != graphics.guiWidth() || height != graphics.guiHeight()) {
            resize(graphics.guiWidth(), graphics.guiHeight());
        }
        graphics.centeredText(font, title, width / 2, top + (compact ? 2 : 7), NexusScreen.GOLD);
        int detailLeft = compact ? left : left + nodeWidth + 8;
        graphics.fill(detailLeft, top + (compact ? 33 : 24), left + panelWidth,
            compact ? footer - 3 : top + 173, NexusScreen.PANEL);
        if (!compact) {
            drawTree(graphics);
        }
        var option = find(selected);
        if (option == null) {
            line(graphics, label("no_upgrades"), detailLeft, top + 36, NexusScreen.TEXT, 2);
        } else if (compact) {
            drawCompactDetails(graphics, option);
        } else {
            drawDetails(graphics, option, detailLeft);
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private void drawCompactDetails(GuiGraphicsExtractor graphics, UpgradeOption option) {
        var definition = option.definition();
        int y = top + 36;
        line(graphics, Component.literal(definition.name()), left, y, NexusScreen.GOLD, 1);
        line(graphics, label("requires_tier", tierName(definition.tier())), left, y + 10, NexusScreen.MUTED, 1);
        line(graphics, label(switch (definition.effect()) {
            case CHUNK_DISCOUNT -> "discount_short";
            case MINING_BONUS -> "mining_bonus_short";
            case HARVEST_BONUS -> "harvest_bonus_short";
            case COMBAT_BONUS -> "combat_bonus_short";
            case BIOME_BONUS -> "biome_bonus_short";
            case HOSTILE_DAMAGE_REDUCTION -> "hostile_damage_reduction_short";
            case NETHER_MILESTONE_DISCOUNT -> "nether_discount_short";
            case FORTUNE_CHANCE -> "fortune_chance_short";
            case FURNACE_REWARD -> "furnace_reward_short";
            case ADDON_ABILITY -> "addon_ability_short";
        }, definition.value(), WorldProgress.FORTUNE_BONUS), left, y + 20, NexusScreen.TEXT, 1);
        var dashboard = FrontierDashboardClient.latest();
        line(graphics, dashboard != null && showAllowance(option) && definition.requires().isEmpty() ? allowance(dashboard) : shortPrerequisites(definition),
            left, y + 30, NexusScreen.MUTED, 1);
        if (y + 50 < footer) {
            line(graphics, label("purchase_price", format(definition.price()), format(balance())), left, y + 40, NexusScreen.MUTED, 1);
            line(graphics, status(option), left, y + 50, NexusScreen.GOLD, 1);
        }
    }

    private void drawTree(GuiGraphicsExtractor graphics) {
        for (int i = 0; i < PAGE_SIZE; i++) {
            var option = optionAt(i);
            if (option == null) {
                break;
            }
            int center = top + 62 + i * 24;
            String id = option.definition().id();
            if (i > 0 && option.definition().requires().contains(optionAt(i - 1).definition().id())) {
                graphics.fill(left + 3, center - 22, left + 4, center, 0xff607d6c);
            }
            int mark = option.status() == Status.OWNED ? 0xff72bb83 : 0xff698275;
            if (id.equals(flashNode) && flashTicks > 0) {
                mark = flashTicks % 8 < 4 ? NexusScreen.GOLD : 0xffb8e9a8;
            } else if (id.equals(selected)) {
                mark = NexusScreen.GOLD;
            }
            graphics.fill(left + 1, center - 2, left + 7, center + 3, mark);
        }
    }

    private void drawDetails(GuiGraphicsExtractor graphics, UpgradeOption option, int x) {
        var definition = option.definition();
        line(graphics, Component.literal(definition.name()), x, top + 32, NexusScreen.GOLD, 2);
        line(graphics, label("requires_tier", tierName(definition.tier())), x, top + 53, NexusScreen.MUTED, 1);
        line(graphics, effect(definition), x, top + 69, NexusScreen.TEXT, 3);
        var dashboard = FrontierDashboardClient.latest();
        var overview = FrontierDashboardClient.overview();
        if (dashboard != null && showAllowance(option)) {
            line(graphics, allowance(dashboard), x, top + 99, NexusScreen.TEXT, 1);
        }
        if (definition.effect() == UpgradeDefinition.Effect.CHUNK_DISCOUNT && overview != null && overview.chunkMap() != null) {
            line(graphics, label("chunk_prices", format(overview.chunkMap().rules().cost()), format(option.projectedCost())),
                x, top + 99, NexusScreen.TEXT, 1);
        }
        line(graphics, shortPrerequisites(definition), x, top + 113, NexusScreen.MUTED, 1);
        line(graphics, label("purchase_price", format(definition.price()), format(balance())),
            x, top + 128, NexusScreen.MUTED, 1);
        line(graphics, status(option), x, top + 144, NexusScreen.GOLD, 2);
    }

    private static boolean showAllowance(UpgradeOption option) {
        return option.definition().effect() == UpgradeDefinition.Effect.FURNACE_REWARD
            && option.status() != Status.FURNACE_INACTIVE;
    }

    private static Component allowance(FrontierDashboardPayload dashboard) {
        return label("furnace_allowance", format(dashboard.furnaceRemaining()), format(dashboard.furnaceCap()));
    }

    private Component effect(UpgradeDefinition definition) {
        return label(switch (definition.effect()) {
            case CHUNK_DISCOUNT -> "discount";
            case MINING_BONUS -> "mining_bonus";
            case HARVEST_BONUS -> "harvest_bonus";
            case COMBAT_BONUS -> "combat_bonus";
            case BIOME_BONUS -> "biome_bonus";
            case HOSTILE_DAMAGE_REDUCTION -> "hostile_damage_reduction";
            case NETHER_MILESTONE_DISCOUNT -> "nether_discount";
            case FORTUNE_CHANCE -> "fortune_chance";
            case FURNACE_REWARD -> "furnace_reward";
            case ADDON_ABILITY -> "addon_ability";
        }, definition.value(), WorldProgress.FORTUNE_BONUS);
    }

    private Component status(UpgradeOption option) {
        if (option.status() != Status.AVAILABLE) {
            return label(option.status().name().toLowerCase(Locale.ROOT));
        }
        if (!tier.supports(option.definition().tier())) {
            return label("tier_lock", tierName(option.definition().tier()));
        }
        if (option.definition().id().equals(pending)) {
            return label("pending");
        }
        if (unconfirmed) {
            return label("unconfirmed");
        }
        if (quotedCost > 0) {
            return label("confirm_detail", format(quotedCost));
        }
        if (!FrontierDashboardClient.hasCommand("upgrade")) {
            return label("permission");
        }
        return label(balance() < option.definition().price() ? "insufficient" : "available");
    }

    private Component shortPrerequisites(UpgradeDefinition definition) {
        if (definition.requires().size() < 2) {
            return prerequisites(definition);
        }
        var required = definition.requires().stream().filter(id -> {
            var option = find(id);
            return option != null && option.status() != Status.OWNED;
        }).findFirst().orElse(definition.requires().getFirst());
        return label("more_requirements", upgradeName(required), definition.requires().size() - 1);
    }

    private Component prerequisites(UpgradeDefinition definition) {
        if (definition.requires().isEmpty()) {
            return label("no_requirements");
        }
        String names = definition.requires().stream().map(this::upgradeName).collect(Collectors.joining(", "));
        return label("requirements", names);
    }

    private String upgradeName(String id) {
        var option = find(id);
        return option == null ? id : option.definition().name();
    }

    private void line(GuiGraphicsExtractor graphics, Component text, int x, int y, int color, int rows) {
        int availableWidth = left + panelWidth - x - 16;
        if (rows == 1) {
            graphics.text(font, font.plainSubstrByWidth(text.getString(), availableWidth), x + 8, y, color, false);
            return;
        }
        for (var part : font.split(text, availableWidth)) {
            graphics.text(font, part, x + 8, y, color, false);
            y += 10;
            if (--rows == 0) {
                return;
            }
        }
    }

    private static Component branchName(Branch branch) {
        return label("branch." + branch.name().toLowerCase(Locale.ROOT));
    }

    private static Component tierName(NexusTier tier) {
        return label("tier." + tier.id());
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
