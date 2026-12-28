package de.dungeoncrawler.bedrock;

import de.dungeoncrawler.gear.Catalog;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.gear.ItemDef;
import org.bukkit.Material;
import org.geysermc.cumulus.form.ModalForm;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.connection.GeyserConnection;
import org.geysermc.geyser.api.entity.custom.CustomEntityDefinition;
import org.geysermc.geyser.api.entity.data.GeyserEntityDataTypes;
import org.geysermc.geyser.api.entity.property.BatchPropertyUpdater;
import org.geysermc.geyser.api.entity.property.type.GeyserBooleanEntityProperty;
import org.geysermc.geyser.api.entity.property.type.GeyserFloatEntityProperty;
import org.geysermc.geyser.api.entity.property.type.GeyserIntEntityProperty;
import org.geysermc.geyser.api.entity.type.GeyserEntity;
import org.geysermc.geyser.api.event.EventRegistrar;
import org.geysermc.geyser.api.event.java.ServerSpawnEntityEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineCustomItemsEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineEntitiesEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineEntityPropertiesEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineResourcePacksEvent;
import org.geysermc.geyser.api.item.custom.v2.CustomItemBedrockOptions;
import org.geysermc.geyser.api.item.custom.v2.CustomItemDefinition;
import org.geysermc.geyser.api.item.custom.v2.component.java.JavaEquippable;
import org.geysermc.geyser.api.item.custom.v2.component.java.JavaItemDataComponents;
import org.geysermc.geyser.api.item.custom.v2.component.java.JavaUseCooldown;
import org.geysermc.geyser.api.pack.PackCodec;
import org.geysermc.geyser.api.pack.ResourcePack;
import org.geysermc.geyser.api.util.Identifier;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * Die einzige Klasse, die Geyser kennt. Sie wird nur geladen, wenn Geyser auf demselben Server läuft, und zwar vom
 * {@link GeyserClassLoader}. Deshalb darf der Rest des Plugins sie nur über {@link GeyserBridge} ansprechen, und sie selbst
 * nur öffentliche Klassen des Plugins benutzen.
 *
 * Geyser fragt beim Serverstart, nach dem Aktivieren aller Plugins, nach Packs, Items und Entities. Danach fängt der Hook
 * das Erscheinen der Stellvertreter-Displays aus {@link BlockShadows} ab und macht daraus auf Bedrock eigene Entities.
 */
public final class GeyserHook implements GeyserBridge, EventRegistrar {
    private static final String NS = "dungeoncrawler";
    private static final Identifier BLOCK = Identifier.of(NS, "block");

    private final Logger log;
    private final Catalog catalog;
    private final Set<String> models;
    private final Path pack;
    /** Stellvertreter-Display -> aktueller Zustand; null = kein Display dieses Plugins. */
    private final Function<UUID, BlockState> states;
    /** Stellvertreter-Display -> Spieler -> Entity in dessen Bedrock-Sitzung. */
    private final Map<UUID, Map<UUID, GeyserEntity>> entities = new ConcurrentHashMap<>();

    private volatile CustomEntityDefinition definition;
    private volatile boolean packReady;
    private volatile int itemCount;

    private GeyserFloatEntityProperty tx, ty, tz, sx, sy, sz, rx, ry, rz, yaw, time;
    private GeyserIntEntityProperty block, seq;
    private GeyserBooleanEntityProperty glow;

    public GeyserHook(Logger log, Catalog catalog, Set<String> models, Path pack, Function<UUID, BlockState> states) {
        this.log = log;
        this.catalog = catalog;
        this.models = models;
        this.pack = pack;
        this.states = states;
        on(GeyserDefineResourcePacksEvent.class, "Bedrock-Pack", this::definePack);
        on(GeyserDefineCustomItemsEvent.class, "Items", this::defineItems);
        on(GeyserDefineEntitiesEvent.class, "Block-Modelle", this::defineEntity);
        on(GeyserDefineEntityPropertiesEvent.class, "Eigenschaften der Block-Modelle", this::defineProperties);
        GeyserApi.api().eventBus().subscribe(this, ServerSpawnEntityEvent.class, this::onSpawn);
    }

    private <T extends org.geysermc.event.Event> void on(Class<T> event, String what, Consumer<T> handler) {
        GeyserApi.api().eventBus().subscribe(this, event, e -> {
            try {
                handler.accept(e);
            } catch (RuntimeException | LinkageError ex) {
                log.warning("Geyser: " + what + " konnten nicht angemeldet werden (" + ex
                        + "). Ist Geyser aktuell? Benötigt wird mindestens die API 2.11.");
            }
        });
    }

    @Override
    public void shutdown() {
        GeyserApi.api().eventBus().unregisterAll(this);
        entities.clear();
    }

    @Override
    public boolean isBedrock(UUID player) {
        return GeyserApi.api().isBedrockPlayer(player);
    }

    @Override
    public boolean modelsReady() {
        return definition != null && glow != null;
    }

    @Override
    public String status() {
        return "API " + GeyserApi.api().geyserApiVersion() + ", Pack " + (packReady ? "ja" : "nein") + ", Items " + itemCount
                + ", Block-Modelle " + (modelsReady() ? "ja" : "nein") + ", verbunden " + GeyserApi.api().onlineConnections().size();
    }

    // ------------------------------------------------------------ Anmeldung beim Start

    private void definePack(GeyserDefineResourcePacksEvent e) {
        e.register(ResourcePack.create(PackCodec.path(pack)));
        packReady = true;
    }

    private void defineItems(GeyserDefineCustomItemsEvent e) {
        for (ItemDef d : catalog.all()) {
            if (!models.contains(d.id())) continue; // selbst ergänzte Items ohne Bild im Pack
            CustomItemDefinition.Builder b = item(d.id(), d.id(), d.name(), d.type() == GearType.MELEE);
            b.component(JavaItemDataComponents.MAX_STACK_SIZE, 1);
            if (d.type() == GearType.ARMOR) {
                b.component(JavaItemDataComponents.EQUIPPABLE, JavaEquippable.of(JavaEquippable.EquipmentSlot.CHEST));
                piece(e, d, "helm", JavaEquippable.EquipmentSlot.HEAD);
                piece(e, d, "beinschutz", JavaEquippable.EquipmentSlot.LEGS);
                piece(e, d, "stiefel", JavaEquippable.EquipmentSlot.FEET);
            }
            if (d.type() == GearType.ARTIFACT) cooldown(b, d.id());
            register(e, d.material(), b);
        }
        for (String m : models) {
            if (m.startsWith("trank_")) {
                String id = "tonic_" + m.substring("trank_".length());
                CustomItemDefinition.Builder b = item(m, m, "Trank", false);
                b.component(JavaItemDataComponents.MAX_STACK_SIZE, 1);
                cooldown(b, id);
                register(e, Gear.BASE, b);
            } else if (m.startsWith("geschenk_")) {
                register(e, Gear.BASE, item(m, m, "Geschenk", false));
            }
        }
        CustomItemDefinition.Builder heal = item("heiltrank", "heiltrank", "Heiltrank", false);
        cooldown(heal, "heiltrank");
        register(e, Gear.BASE, heal);
        register(e, Gear.BASE, item("kristall", "kristall", "Kristall", false));
        register(e, Gear.BASE, item("glueckskiste", "glueckskiste", "Glückskiste", false));
        // Das Ausrüstungs-Item sieht auf Java aus wie ein Vanilla-Bündel
        register(e, Gear.BASE, CustomItemDefinition.builder(Identifier.of(NS, "menue"), Identifier.of("minecraft", "bundle"))
                .displayName("Ausrüstung").bedrockOptions(CustomItemBedrockOptions.builder().icon(NS + ".menue").allowOffhand(false)));
    }

    private void piece(GeyserDefineCustomItemsEvent e, ItemDef d, String part, JavaEquippable.EquipmentSlot slot) {
        String id = d.id() + "_" + part;
        if (!models.contains(id)) return;
        CustomItemDefinition.Builder b = item(id, id, d.name(), false);
        b.component(JavaItemDataComponents.MAX_STACK_SIZE, 1);
        b.component(JavaItemDataComponents.EQUIPPABLE, JavaEquippable.of(slot));
        register(e, Gear.BASE, b);
    }

    private static CustomItemDefinition.Builder item(String id, String model, String name, boolean handheld) {
        return CustomItemDefinition.builder(Identifier.of(NS, id), Identifier.of(Gear.MODEL_NS, model))
                .displayName(name)
                .bedrockOptions(CustomItemBedrockOptions.builder().icon(NS + "." + id).allowOffhand(true).displayHandheld(handheld));
    }

    /**
     * Abklingzeit-Gruppe des Items. Der Client sperrt das Item beim Benutzen sofort für die hier genannte Zeit, die richtige
     * schickt der Server direkt danach. Deshalb kurz: Findet ein Artefakt kein Ziel, bliebe es sonst grundlos gesperrt.
     */
    private static void cooldown(CustomItemDefinition.Builder b, String id) {
        b.component(JavaItemDataComponents.USE_COOLDOWN, JavaUseCooldown.builder().seconds(0.5f)
                .cooldownGroup(Identifier.of(Gear.MODEL_NS, "cd_" + id)));
    }

    private void register(GeyserDefineCustomItemsEvent e, Material base, CustomItemDefinition.Builder b) {
        try {
            e.register(Identifier.of(base.getKey().toString()), b.build());
            itemCount++;
        } catch (RuntimeException ex) {
            log.warning("Geyser: Item konnte nicht angemeldet werden: " + ex.getMessage());
        }
    }

    private void defineEntity(GeyserDefineEntitiesEvent e) {
        CustomEntityDefinition d = CustomEntityDefinition.of(BLOCK);
        e.register(d);
        definition = d;
    }

    private void defineProperties(GeyserDefineEntityPropertiesEvent e) {
        if (definition == null) return;
        tx = number(e, "tx", -64, 64);
        ty = number(e, "ty", -64, 64);
        tz = number(e, "tz", -64, 64);
        sx = number(e, "sx", 0, 64);
        sy = number(e, "sy", 0, 64);
        sz = number(e, "sz", 0, 64);
        rx = number(e, "rx", -180, 180);
        ry = number(e, "ry", -180, 180);
        rz = number(e, "rz", -180, 180);
        yaw = number(e, "yaw", -180, 180);
        time = number(e, "time", 0, 60);
        block = e.registerIntegerProperty(BLOCK, Identifier.of(NS, "block"), 0, 1000, 0);
        seq = e.registerIntegerProperty(BLOCK, Identifier.of(NS, "seq"), 0, BlockState.MAX_SEQ, 0);
        glow = e.registerBooleanProperty(BLOCK, Identifier.of(NS, "glow"), false);
    }

    private static GeyserFloatEntityProperty number(GeyserDefineEntityPropertiesEvent e, String name, float min, float max) {
        return e.registerFloatProperty(BLOCK, Identifier.of(NS, name), min, max, 0f);
    }

    // ------------------------------------------------------------ Block-Modelle (läuft in Geyser-Threads)

    private void onSpawn(ServerSpawnEntityEvent e) {
        if (!modelsReady() || states.apply(e.uuid()) == null) return;
        UUID shadow = e.uuid(), player = e.connection().javaUuid();
        e.definition(definition);
        e.preSpawnConsumer(entity -> {
            entity.override(GeyserEntityDataTypes.SCALE, 1f); // Text-Displays haben bei Geyser die Größe 0
            entities.computeIfAbsent(shadow, k -> new ConcurrentHashMap<>()).put(player, entity);
            BlockState s = states.apply(shadow); // erst jetzt lesen: der Zustand kann sich inzwischen geändert haben
            if (s == null) entities.remove(shadow);
            else write(entity, s);
        });
    }

    @Override
    public void update(UUID shadow, UUID player, BlockState s) {
        Map<UUID, GeyserEntity> sessions = entities.get(shadow);
        GeyserEntity entity = sessions == null ? null : sessions.get(player);
        if (entity != null) write(entity, s);
    }

    private void write(GeyserEntity entity, BlockState s) {
        entity.updatePropertiesBatched(u -> {
            Pose p = s.pose();
            put(u, tx, p.tx(), 64);
            put(u, ty, p.ty(), 64);
            put(u, tz, p.tz(), 64);
            put(u, sx, p.sx(), 64);
            put(u, sy, p.sy(), 64);
            put(u, sz, p.sz(), 64);
            put(u, rx, p.rx(), 180);
            put(u, ry, p.ry(), 180);
            put(u, rz, p.rz(), 180);
            put(u, yaw, s.yaw(), 180);
            put(u, time, s.time(), 60);
            u.update(block, s.block());
            u.update(seq, s.seq());
            u.update(glow, s.glow());
        }, false);
    }

    private static void put(BatchPropertyUpdater u, GeyserFloatEntityProperty property, float value, float limit) {
        u.update(property, Float.isFinite(value) ? Math.max(-limit, Math.min(limit, value)) : 0f);
    }

    @Override
    public void forget(UUID shadow) {
        entities.remove(shadow);
    }

    @Override
    public void forgetPlayer(UUID player) {
        for (Map<UUID, GeyserEntity> m : entities.values()) m.remove(player);
    }

    // ------------------------------------------------------------ Formulare

    @Override
    public boolean ask(UUID player, String title, String content, String yes, String no, Consumer<Boolean> answer) {
        GeyserConnection c = GeyserApi.api().connectionByUuid(player);
        return c != null && c.sendForm(ModalForm.builder().title(title).content(content).button1(yes).button2(no)
                .validResultHandler(r -> answer.accept(r.clickedFirst())));
    }
}
