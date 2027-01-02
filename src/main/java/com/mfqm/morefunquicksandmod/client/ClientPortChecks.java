package com.mfqm.morefunquicksandmod.client;

import com.mfqm.morefunquicksandmod.MFQM;
import com.mfqm.morefunquicksandmod.registry.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

/** Enabled only by -PmfqmClientChecks in a copied isolated save. */
@EventBusSubscriber(modid = MFQM.MOD_ID, value = Dist.CLIENT)
public final class ClientPortChecks {
    private static int readyTicks;
    private static boolean finished;
    private static boolean preview;
    private static boolean requestedScreenshot;
    private static int previewTicks;
    private static int previewPass;
    private static volatile boolean sceneBuilt;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (clayTicks >= 0) { checkClayTravel(Minecraft.getInstance()); return; }
        if (surfaceView >= 0) { captureSurfaces(Minecraft.getInstance()); return; }
        if (preview) {
            Minecraft game=Minecraft.getInstance();
            if (!sceneBuilt || game.level==null || game.player==null || requestedScreenshot) return;
            var sample=game.level.getBlockState(new net.minecraft.core.BlockPos(2,253,10));
            if (!sample.is(ModBlocks.byId("tar")) || ++previewTicks<120) return;
            requestedScreenshot=true;
            String screenshot=previewPass==0?"mfqm-texture-scene.png":"mfqm-texture-flow.png";
            net.minecraft.client.Screenshot.grab(game.gameDirectory,screenshot,game.getMainRenderTarget(),1,
                    message -> game.execute(() -> {
                        MFQM.LOGGER.info("MFQM_TEXTURE_SCENE_SAVED {}",message.getString());
                        if(previewPass++==0) {
                            var server=game.getSingleplayerServer();
                            if(server==null){game.stop();return;}
                            var id=game.player.getUUID();
                            server.execute(() -> {
                                var player=server.getPlayerList().getPlayer(id);
                                if(player==null){game.execute(game::stop);return;}
                                player.teleportTo(player.level(),11,266,32,java.util.Set.of(),180,34,false);
                                game.execute(() -> {previewTicks=0;requestedScreenshot=false;});
                            });
                        } else { preview=false;AdhesiveClientScene.start(game); }
                    }));
            return;
        }
        if (!Boolean.getBoolean("mfqm.clientChecks") || finished) return;
        Minecraft game = Minecraft.getInstance();
        if (game.level == null || game.player == null || readyTicks++ < 40) return;
        finished = true;
        try {
            var codeSource=MFQM.class.getProtectionDomain().getCodeSource().getLocation().toURI();
            if(Boolean.getBoolean("mfqm.installedChecks")) {
                require(codeSource.getPath().endsWith(".jar"),"installed validation must load the packaged JAR: "+codeSource);
                MFQM.LOGGER.info("MFQM_INSTALLED_JAR_LOADED {}",codeSource);
                try(var jar=new java.util.zip.ZipFile(java.nio.file.Path.of(codeSource).toFile());
                    var stream=jar.getInputStream(jar.getEntry("icon.png"));
                    var icon=com.mojang.blaze3d.platform.NativeImage.read(stream)) {
                    require(icon.getWidth()==256 && icon.getHeight()==256,"packaged icon is actually decoded by the game");
                    MFQM.LOGGER.info("MFQM_MOD_ICON_VERIFIED pngDecoded=true width=256 height=256");
                }
            }
            CreativeModeTabs.tryRebuildTabContents(game.level.enabledFeatures(), true, game.level.registryAccess());
            int visible = ModCreativeTabs.MFQM_TAB.get().getDisplayItems().size();
            long expected = ModItems.entries().keySet().stream().filter(ModItems::isCreativeVisible).count() + 32; // 1 white + 1 concealed + 15 dyed coated boards + 15 dyed glue buckets.
            require(visible == expected && visible > 140, "creative category count " + visible + " expected " + expected);
            var displayed=new java.util.ArrayList<>(ModCreativeTabs.MFQM_TAB.get().getDisplayItems());
            checkCreativeVariants(displayed);
            int coated=-1,concealed=-1,empty=-1;
            for(int i=0;i<displayed.size();i++)if(displayed.get(i).is(ModItems.byId("sticky_board"))) {
                var stack=displayed.get(i);
                int amount=com.mfqm.morefunquicksandmod.item.StickyBoardItem.charge(stack);
                if(amount==7) {
                    if(com.mfqm.morefunquicksandmod.item.StickyBoardItem.concealed(stack)) concealed=i;
                    else coated=i;
                } else if(amount==0) empty=i;
            }
            require(coated>=0 && concealed==coated+1 && empty==concealed+1,"creative tab lists coated, concealed and empty boards contiguously");
            String coatedName=displayed.get(coated).getHoverName().getString();
            String concealedName=displayed.get(concealed).getHoverName().getString();
            String emptyName=displayed.get(empty).getHoverName().getString();
            require(!coatedName.equals(emptyName) && !concealedName.equals(coatedName) && !concealedName.equals(emptyName),"board variant names visibly differ");
            MFQM.LOGGER.info("MFQM_CREATIVE_BOARD_VARIANTS_COMPLETE coated={} concealed={} empty={} adjacent=true",coatedName,concealedName,emptyName);
            for (var entry : ModItems.entries().entrySet()) {
                Identifier id = Identifier.fromNamespaceAndPath(MFQM.MOD_ID, entry.getKey());
                require(game.getResourceManager().getResource(id.withPath("items/" + id.getPath() + ".json")).isPresent(), "item definition " + id);
                require(!(game.getModelManager().getItemModel(id) instanceof MissingItemModel), "baked item model " + id);
            }
            for (var holder : ModBlocks.entries().values()) for (var state : holder.get().getStateDefinition().getPossibleStates()) {
                var shaper = game.getBlockRenderer().getBlockModelShaper();
                require(shaper.getBlockModel(state) != game.getModelManager().getMissingBlockStateModel(), "state model " + state);
                require(!shaper.getParticleIcon(state).contents().name().equals(MissingTextureAtlasSprite.getLocation()), "state texture " + state);
            }
            verifyLegacyFaces(game);
            GlueCoatingRenderer.checkEyeMasks();
            LegacyTextureChecks.verify(game);
            for (var fluid : ModFluids.entries().values()) {
                var extension = IClientFluidTypeExtensions.of(fluid.type().get());
                for (var texture : new Identifier[]{extension.getStillTexture(), extension.getFlowingTexture()}) {
                    require(!texture.equals(MissingTextureAtlasSprite.getLocation()), "fluid extension " + fluid.id());
                    require(game.getResourceManager().getResource(texture.withPath("textures/" + texture.getPath() + ".png")).isPresent(), "fluid texture " + texture);
                }
            }
            for (var holder : ModEntities.ENTITIES.getEntries()) {
                var entity = holder.get().create(game.level, EntitySpawnReason.TRIGGERED);
                require(entity != null && game.getEntityRenderDispatcher().getRenderer(entity) != null, "renderer " + holder.getId());
            }
            for (String medium : new String[]{"mud", "mucus", "tar", "honey", "glue"}) for (int coverage=1; coverage<=10; coverage++) {
                var coating=new MuddyPlayerLayer.Coating(coverage, 1000, medium);
                var texture=coating.texture();
                require(game.getResourceManager().getResource(texture).isPresent(), "coating texture " + texture);
                var gpu=game.getTextureManager().getTexture(texture).getTexture();
                require(gpu.getWidth(0)==128 && gpu.getHeight(0)==64, "loaded coating UV size " + texture);
            }
            require(!new MuddyPlayerLayer.Coating(10,1000,"tar").texture().equals(
                    new MuddyPlayerLayer.Coating(10,1000,"honey").texture()), "tar and honey use distinct coatings");
            StruggleVisualChecks.run(game);
            verifyInput(game);
            ChineseLanguageChecks.run(game);
            MFQM.LOGGER.info("MFQM_CLIENT_CHECKS_COMPLETE items={} visible={} blocks={} fluids={} entities=18",
                    ModItems.entries().size(), visible, ModBlocks.entries().size(), ModFluids.entries().size());
        } catch (Throwable failure) { MFQM.LOGGER.error("MFQM_CLIENT_CHECKS_FAILED", failure); }
        if (Boolean.getBoolean("mfqm.shaderChecks")) { ShaderClientChecks.start(game); return; }
        if (Boolean.getBoolean("mfqm.adhesiveVisualChecks")) { AdhesiveVisualClientChecks.start(game); return; }
        if (Boolean.getBoolean("mfqm.coatingChecks")) { CoatingClientChecks.start(game); return; }
        if (Boolean.getBoolean("mfqm.dynamicAdhesionChecks")) { DynamicAdhesionClientChecks.start(game); return; }
        if (Boolean.getBoolean("mfqm.boundedOnly")) { BoundedAdhesionClientChecks.start(game); return; }
        if (Boolean.getBoolean("mfqm.actionsOnly")) { ViscosityActionChecks.start(game); return; }
        if (Boolean.getBoolean("mfqm.viscosityChecks")) { ViscosityClientChecks.start(game); return; }
        if (Boolean.getBoolean("mfqm.textureChecks")) { prepareClayTravel(game); return; }
        game.stop();
    }
    private static void checkCreativeVariants(java.util.List<net.minecraft.world.item.ItemStack> displayed) {
        var search = CreativeModeTabs.searchTab().getDisplayItems();
        var mud = search.stream().map(stack -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()))
                .filter(id -> id.getPath().equals("mud") || id.getPath().startsWith("mud_variant_")).toList();
        MFQM.LOGGER.info("MFQM_CREATIVE_MUD {}",mud);
        require(mud.contains(Identifier.withDefaultNamespace("mud")), "vanilla mud in search");
        require(mud.stream().filter(id -> id.getNamespace().equals("mfqm")).count()==4,"four MFQM mud depths");
        var game = Minecraft.getInstance();
        for (int i=0;i<4;i++) {
            var stack = ModItems.byId(i==0?"mud":"mud_variant_"+i).getDefaultInstance();
            var hint = net.minecraft.network.chat.Component.translatable("tooltip.mfqm.mud_depth_"+i).getString();
            var lines = stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(game.level),
                    game.player, net.minecraft.world.item.TooltipFlag.NORMAL);
            require(!hint.startsWith("tooltip.") && lines.stream().anyMatch(line -> line.getString().equals(hint)),
                    "depth tooltip "+i+" "+lines);
        }
        var names = new java.util.HashSet<String>();
        for (var stack : displayed) {
            if (!(stack.getItem() instanceof com.mfqm.morefunquicksandmod.item.LegacyBlockItem)) continue;
            String name = stack.getHoverName().getString();
            require(names.add(name),"duplicate block name "+name+" at "+stack);
        }
        for (String id : java.util.List.of("soft_snow_variant_1","moor_grass_variant_1","moor_grass_variant_2",
                "blossom_slab_variant_2","blossom_slab_variant_3","blossom_slab_variant_4")) {
            var item = ModItems.byId(id);
            require(item instanceof com.mfqm.morefunquicksandmod.item.LegacyBlockItem
                    && displayed.stream().noneMatch(s -> s.is(item)) && search.stream().noneMatch(s -> s.is(item)),
                    "registered hidden variant "+id);
        }
        MFQM.LOGGER.info("MFQM_CREATIVE_VARIANTS uniqueBlocks={} hiddenAliases=6",names.size());
    }

    private static void verifyLegacyFaces(Minecraft game) {
        var random = net.minecraft.util.RandomSource.create(0);
        int checked = 0;
        for (String id : new String[]{"hardened_clay", "soft_gravel", "sandstone_trap"}) {
            for (int v = 0; v < 16; v++) {
                var state = com.mfqm.morefunquicksandmod.gameplay.MediumReactions.block(id, v);
                var parts = game.getBlockRenderer().getBlockModel(state).collectParts(random);
                for (var face : net.minecraft.core.Direction.values()) {
                    boolean end = face.getAxis().isVertical();
                    boolean top = face == net.minecraft.core.Direction.UP;
                    String expected = switch (id) {
                        case "hardened_clay" -> "mfqm:blocks/clay0_" + (top ? Math.min(v, 4) : 0);
                        case "soft_gravel" -> "mfqm:blocks/softgravel" + (v == 1 ? 2 : v == 2 ? 3 : end ? 0 : 1);
                        default -> "minecraft:block/" + (end ? (top || v == 1 || v == 2 ? "sandstone_top" : "sandstone_bottom")
                                : v == 1 ? "chiseled_sandstone" : v == 2 ? "cut_sandstone" : "sandstone");
                    };
                    var quads = parts.stream().flatMap(part -> part.getQuads(face).stream()).toList();
                    require(quads.size() == 1 && quads.getFirst().sprite().contents().name().toString().equals(expected),
                            "face " + face + " for " + state + " expected " + expected);
                    checked++;
                }
            }
        }
        MFQM.LOGGER.info("MFQM_LEGACY_FACES_COMPLETE faces={}", checked);
    }

    private static void verifyInput(Minecraft game) {
        require(!com.mfqm.morefunquicksandmod.ModConfig.CLIENT.enableStruggleKey.get(),"dedicated input defaults off, including upgraded configurations");
        var key=new net.minecraft.client.input.KeyEvent(org.lwjgl.glfw.GLFW.GLFW_KEY_F,0,0);
        MfqmClient.key(new net.neoforged.neoforge.client.event.InputEvent.Key(key,org.lwjgl.glfw.GLFW.GLFW_PRESS));
        MfqmClient.key(new net.neoforged.neoforge.client.event.InputEvent.Key(key,org.lwjgl.glfw.GLFW.GLFW_RELEASE));
        require(!MfqmClient.takeStrugglePress(),"default F input stays disabled until manually enabled");
        var state=com.mfqm.morefunquicksandmod.gameplay.QuicksandPhysics.state(game.player);
        String material=state.material;int connections=state.adhesiveConnections;
        var originalMappings=game.options.keyMappings;
        var struggle=java.util.Arrays.stream(originalMappings).filter(mapping->mapping.getName().equals("key.mfqm.struggle")).findFirst().orElseThrow();
        var savedKey=struggle.getKey();
        var savedModifier=struggle.getKeyModifier();
        try {
        state.material="";state.adhesiveConnections=1;
        verifyNoInputHint(game);
        net.minecraft.client.KeyMapping.click(game.options.keySwapOffhand.getKey());
        MfqmClient.beforeTick(new ClientTickEvent.Pre());
        require(game.options.keySwapOffhand.consumeClick(),"disabled dedicated F preserves vanilla offhand swap while tethered");
        int hiddenEntries=verifyKeyMenu(game,false);
        com.mfqm.morefunquicksandmod.ModConfig.CLIENT.enableStruggleKey.set(true);
        verifyNoInputHint(game);
        require(verifyKeyMenu(game,true)==hiddenEntries+1,"enabling adds exactly one editable key entry");
        MfqmClient.key(new net.neoforged.neoforge.client.event.InputEvent.Key(key,org.lwjgl.glfw.GLFW.GLFW_PRESS));
        MfqmClient.key(new net.neoforged.neoforge.client.event.InputEvent.Key(key,org.lwjgl.glfw.GLFW.GLFW_RELEASE));
        require(MfqmClient.takeStrugglePress(),"short PRESS+RELEASE between ticks retains one request");
        require(!MfqmClient.takeStrugglePress(),"request consumed only once");
        MfqmClient.key(new net.neoforged.neoforge.client.event.InputEvent.Key(key,org.lwjgl.glfw.GLFW.GLFW_REPEAT));
        require(!MfqmClient.takeStrugglePress(),"held operating-system REPEAT cannot struggle again");
        net.minecraft.client.KeyMapping.click(game.options.keySwapOffhand.getKey());
        MfqmClient.key(new net.neoforged.neoforge.client.event.InputEvent.Key(key,org.lwjgl.glfw.GLFW.GLFW_PRESS));
        MfqmClient.key(new net.neoforged.neoforge.client.event.InputEvent.Key(key,org.lwjgl.glfw.GLFW.GLFW_RELEASE));
        MfqmClient.beforeTick(new ClientTickEvent.Pre());
        require(!game.options.keySwapOffhand.consumeClick(),"F cannot exchange offhand while outside with a live tether");
        require(MfqmClient.takeStrugglePress(),"matched short tap remains queued after swap suppression");
        net.minecraft.client.KeyMapping.click(game.options.keySwapOffhand.getKey());
        MfqmClient.key(new net.neoforged.neoforge.client.event.InputEvent.Key(key,org.lwjgl.glfw.GLFW.GLFW_REPEAT));
        MfqmClient.beforeTick(new ClientTickEvent.Pre());
        require(!game.options.keySwapOffhand.consumeClick() && !MfqmClient.takeStrugglePress(),"held repeat cannot swap or create an extra struggle");
        require(!game.hasControlDown(),"isolated modifier case does not hold physical Ctrl");
        struggle.setKeyModifierAndCode(net.neoforged.neoforge.client.settings.KeyModifier.CONTROL,savedKey);
        net.minecraft.client.KeyMapping.resetMapping();
        net.minecraft.client.KeyMapping.click(game.options.keySwapOffhand.getKey());
        MfqmClient.key(new net.neoforged.neoforge.client.event.InputEvent.Key(key,org.lwjgl.glfw.GLFW.GLFW_PRESS));
        MfqmClient.beforeTick(new ClientTickEvent.Pre());
        require(game.options.keySwapOffhand.consumeClick() && !MfqmClient.takeStrugglePress(),"Ctrl+F mapping preserves unmodified F swap while trapped");
        struggle.setKeyModifierAndCode(savedModifier,savedKey);net.minecraft.client.KeyMapping.resetMapping();
        var screen=game.screen;game.screen=new net.minecraft.client.gui.screens.PauseScreen(false);
        MfqmClient.key(new net.neoforged.neoforge.client.event.InputEvent.Key(key,org.lwjgl.glfw.GLFW.GLFW_PRESS));
        require(!MfqmClient.takeStrugglePress(),"menu keypress does not leak into resumed game");game.screen=screen;
        MfqmClient.key(new net.neoforged.neoforge.client.event.InputEvent.Key(key,org.lwjgl.glfw.GLFW.GLFW_PRESS));
        com.mfqm.morefunquicksandmod.ModConfig.CLIENT.enableStruggleKey.set(false);
        require(!MfqmClient.takeStrugglePress(),"turning off discards an already queued request");
        com.mfqm.morefunquicksandmod.ModConfig.CLIENT.enableStruggleKey.set(true);
        require(!MfqmClient.takeStrugglePress(),"reenabling cannot replay discarded requests");
        var customKey=com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(org.lwjgl.glfw.GLFW.GLFW_KEY_G);
        struggle.setKey(customKey);net.minecraft.client.KeyMapping.resetMapping();
        com.mfqm.morefunquicksandmod.ModConfig.CLIENT.enableStruggleKey.set(false);
        verifyKeyMenu(game,false);
        require(game.options.keyMappings==originalMappings && struggle.getKey().equals(customKey),"hidden menus retain the original options array and customized key");
        com.mfqm.morefunquicksandmod.ModConfig.CLIENT.enableStruggleKey.set(true);
        var customEvent=new net.minecraft.client.input.KeyEvent(org.lwjgl.glfw.GLFW.GLFW_KEY_G,0,0);
        MfqmClient.key(new net.neoforged.neoforge.client.event.InputEvent.Key(customEvent,org.lwjgl.glfw.GLFW.GLFW_PRESS));
        require(MfqmClient.takeStrugglePress(),"custom binding remains usable after enabling again");
        MFQM.LOGGER.info("MFQM_STRUGGLE_INPUT_CHECKS_COMPLETE defaultOff=true vanillaSwap=true noHints=true hiddenMenu=true noHiddenConflict=true customBindingRetained=true modifierMismatchSwap=true shortTap=true repeat=false heldRepeatSwap=false enabledTetherSwap=false menuLeak=false queuedReplay=false");
        } finally {
            state.material=material;state.adhesiveConnections=connections;
            struggle.setKeyModifierAndCode(savedModifier,savedKey);net.minecraft.client.KeyMapping.resetMapping();game.options.save();
            com.mfqm.morefunquicksandmod.ModConfig.CLIENT.enableStruggleKey.set(false);MfqmClient.takeStrugglePress();
        }
    }
    private static void verifyNoInputHint(Minecraft game) {
        try {
            var field=net.minecraft.client.gui.Gui.class.getDeclaredField("overlayMessageString");field.setAccessible(true);
            String sentinel="MFQM optional input hint check";
            game.gui.setOverlayMessage(net.minecraft.network.chat.Component.literal(sentinel),false);
            MfqmClient.tick(new ClientTickEvent.Post());
            require(((net.minecraft.network.chat.Component)field.get(game.gui)).getString().equals(sentinel),"trapping cannot replace actionbar with an input hint");
            game.gui.setOverlayMessage(net.minecraft.network.chat.Component.empty(),false);
        } catch(ReflectiveOperationException failure){throw new IllegalStateException("actionbar hint validation failed",failure);}
    }
    private static int verifyKeyMenu(Minecraft game,boolean enabled) {
        var previous=game.screen;
        try {
            var screen=new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(new net.minecraft.client.gui.screens.PauseScreen(false),game.options);
            game.setScreen(screen);
            var list=screen.children().stream().filter(child->child instanceof net.minecraft.client.gui.screens.options.controls.KeyBindsList)
                    .map(child->(net.minecraft.client.gui.screens.options.controls.KeyBindsList)child).findFirst().orElseThrow();
            list.refreshEntries();int entries=0,optional=0;
            for(var entry:list.children())if(entry instanceof net.minecraft.client.gui.screens.options.controls.KeyBindsList.KeyEntry) {
                var field=entry.getClass().getDeclaredField("key");field.setAccessible(true);
                var mapping=(net.minecraft.client.KeyMapping)field.get(entry);entries++;
                if(mapping.getName().equals("key.mfqm.struggle"))optional++;
                if(!enabled && mapping==game.options.keySwapOffhand) {
                    var collision=entry.getClass().getDeclaredField("hasCollision");collision.setAccessible(true);
                    require(!collision.getBoolean(entry),"disabled F is excluded from actual vanilla menu conflict marking");
                }
            }
            require(optional==(enabled?1:0),"actual key menu visibility follows setting immediately");return entries;
        } catch(ReflectiveOperationException failure){throw new IllegalStateException("actual key menu validation failed",failure);}
        finally {game.setScreen(previous);}
    }
    /** Only used in the copied validation world, never in a normal game. */
    // Exercise both placed geometry and held items in the isolated texture test world.
    private static int clayTicks = -1;
    private static net.minecraft.client.player.ClientInput savedInput;
    private static double crossingZ, entryY;
    private static boolean deepClay = true;
    private static boolean stagingClay;

    // A two-column clay pit with a half-step leading onto dry land. No movement
    // corrections after entry: let vanilla input, collision and networking drive the test.
    private static void prepareClayTravel(Minecraft game) {
        var server = game.getSingleplayerServer();
        var id = game.player.getUUID();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            var level = p.level();
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, net.minecraft.world.item.ItemStack.EMPTY);
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.item.ItemStack.EMPTY);
            p.removeAllEffects();
            for (int x=118; x<=122; x++) for (int z=-2; z<=14; z++) {
                var pos = new net.minecraft.core.BlockPos(x,252,z);
                int bottom = deepClay ? 9 : 1;
                level.setBlock(pos.below(bottom),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
                for (int d=1; d<bottom; d++) level.setBlock(pos.below(d),
                        com.mfqm.morefunquicksandmod.gameplay.MediumReactions.block("sinking_clay",12),3);
                for (int y=1; y<=4; y++) level.setBlock(pos.above(y),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
                level.setBlock(pos,deepClay || z<2 ? com.mfqm.morefunquicksandmod.gameplay.MediumReactions.block("sinking_clay",z<1?12:2)
                        : z==2 ? net.minecraft.world.level.block.Blocks.STONE_SLAB.defaultBlockState()
                        : net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
            }
            // Stand above the pit until the client has the whole column. Otherwise
            // it can predict a fall through unloaded clay before input starts.
            level.setBlock(new net.minecraft.core.BlockPos(120,253,0),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
            p.teleportTo(level,120.5,254,.5,java.util.Set.of(),0,0,false);
            p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            game.execute(() -> { stagingClay=true; clayTicks=0; });
        });
    }

    private static void checkClayTravel(Minecraft game) {
        var p = game.player;
        if (p==null) return;
        if (stagingClay) {
            var platform=new net.minecraft.core.BlockPos(120,253,0);
            if (++clayTicks<10 || !p.level().getBlockState(platform).is(net.minecraft.world.level.block.Blocks.STONE)
                    || !p.level().getBlockState(platform.below(deepClay?9:1)).is(
                            com.mfqm.morefunquicksandmod.gameplay.MediumReactions.block("sinking_clay",0).getBlock())) return;
            stagingClay=false;
            clayTicks=0;
            var id=p.getUUID();
            var server=game.getSingleplayerServer();
            server.execute(() -> {
                var player=server.getPlayerList().getPlayer(id);
                var level=player.level();
                level.removeBlock(platform,false);
                player.teleportTo(level,120.5,252.48,.5,java.util.Set.of(),0,0,false);
                player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            });
            return;
        }
        if (++clayTicks<16) return;
        if (clayTicks==16) {
            entryY=p.getY();
            savedInput=p.input;
            p.input=new net.minecraft.client.player.ClientInput() {
                @Override public void tick() {
                    keyPresses=new net.minecraft.world.entity.player.Input(true,false,false,false,false,false,false);
                    moveVector=new net.minecraft.world.phys.Vec2(0,1);
                }
            };
        }
        if (clayTicks==56) crossingZ=p.getZ();
        if (clayTicks!=116) return;
        p.input=savedInput;
        savedInput=null;
        var server=game.getSingleplayerServer();
        var id=p.getUUID();
        server.execute(() -> {
            var player=server.getPlayerList().getPlayer(id);
            double z=player.getZ(), y=player.getY();
            game.execute(() -> {
                MFQM.LOGGER.info("MFQM_CLAY_TRAVEL startZ=0.5 after40={} endZ={} serverZ={} serverY={}",crossingZ,p.getZ(),z,y);
                clayTicks=-1;
                if (deepClay) {
                    MFQM.LOGGER.info("MFQM_DEEP_CLAY entryY={} endY={} serverZ={}",entryY,y,z);
                    if (z<=1 || y<=244 || y>=entryY || Math.abs(p.getZ()-z)>.5) {
                        MFQM.LOGGER.error("MFQM_CLIENT_CHECKS_FAILED deep clay travel");
                        game.stop();
                        return;
                    }
                    deepClay=false;
                    prepareClayTravel(game);
                    return;
                }
                if (crossingZ<=1 || z<=3 || y<252.99 || Math.abs(p.getZ()-z)>.5) {
                    MFQM.LOGGER.error("MFQM_CLIENT_CHECKS_FAILED clay crossing or bank exit");
                    game.stop();
                    return;
                }
                prepareSurfaces(game);
            });
        });
    }

    private static int surfaceView = -1;
    private static final String[] SURFACES = {"tangleroot_moss", "dense_web", "larvae", "leaves_pile",
            "custom_lily_pad", "lure", "moor_grass", "tendrils", "blossom_slab"};

    private static void prepareSurfaces(Minecraft game) {
        var server = game.getSingleplayerServer();
        var id = game.player.getUUID();
        game.options.hideGui = false;
        game.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(id);
            var level = player.level();
            level.setDayTime(6000);
            level.setWeatherParameters(6000, 0, false, false);
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            var base = new net.minecraft.core.BlockPos(100, 253, 0);
            for (int x = -6; x <= 6; x++) for (int z = -3; z <= 10; z++)
                level.setBlock(base.offset(x,-1,z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            var web = ModBlocks.byId("dense_web").defaultBlockState();
            level.setBlock(base, web, 3);
            level.setBlock(base.above(), web, 3);
            require(level.getBlockState(base).getShape(level,base).max(net.minecraft.core.Direction.Axis.Y) == 1, "stacked web");
            level.removeBlock(base.above(),false);
            require(Math.abs(level.getBlockState(base).getShape(level,base).max(net.minecraft.core.Direction.Axis.Y) - .8) < .001, "exposed web");
            level.setBlock(base.east(), web, 3);
            level.setBlock(base.east().above(), web, 3);
            level.setBlock(base.west(), ModBlocks.byId("larvae").defaultBlockState(), 3);
            level.setBlock(base.west(2), ModBlocks.byId("leaves_pile").defaultBlockState(), 3);
            level.setBlock(base.east(2).above(), ModBlocks.byId("tangleroot_moss").defaultBlockState(), 3);
            for (int i=0; i<SURFACES.length; i++)
                player.getInventory().setItem(i,new net.minecraft.world.item.ItemStack(ModItems.byId(SURFACES[i])));
            player.teleportTo(level,100.5,253,4.5,java.util.Set.of(),180,14,false);
            game.execute(() -> surfaceView = 0);
        });
    }

    private static void captureSurfaces(Minecraft game) {
        if (requestedScreenshot || game.player == null) return;
        game.player.getInventory().setSelectedSlot(surfaceView / 2);
        game.options.hideGui = surfaceView >= 5 && surfaceView != 12;
        game.options.setCameraType(surfaceView >= 5 || surfaceView % 2 == 0 ? net.minecraft.client.CameraType.FIRST_PERSON
                : net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        if (++previewTicks < (surfaceView == 0 ? 80 : 22)) return;
        requestedScreenshot = true;
        String file = "mfqm-surface-" + surfaceView + ".png";
        net.minecraft.client.Screenshot.grab(game.gameDirectory,file,game.getMainRenderTarget(),1,
                message -> game.execute(() -> {
                    MFQM.LOGGER.info("MFQM_SURFACE_SAVED {}",message.getString());
                    previewTicks = 0;
                    requestedScreenshot = false;
                    if (++surfaceView == 4) {
                        var server = game.getSingleplayerServer();
                        var id = game.player.getUUID();
                        server.execute(() -> {
                            var player = server.getPlayerList().getPlayer(id);
                            player.teleportTo(player.level(),99.5,253,1.7,java.util.Set.of(),180,36,false);
                        });
                    } else if (surfaceView == 5 || surfaceView == 6) {
                        var server = game.getSingleplayerServer();
                        var id = game.player.getUUID();
                        boolean disturb = surfaceView == 6;
                        server.execute(() -> {
                            var player = server.getPlayerList().getPlayer(id);
                            var level = player.level();
                            var start = new net.minecraft.core.BlockPos(103,253,5);
                            com.mfqm.morefunquicksandmod.gameplay.SurfacePortChecks.scene(level,start,disturb);
                            if (!disturb) {
                                level.setBlock(new net.minecraft.core.BlockPos(100,257,7),
                                        net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState(),3);
                                player.teleportTo(level,100.5,258,7.5,java.util.Set.of(),180,70,false);
                            }
                        });
                    } else if (surfaceView == 7 || surfaceView == 8) {
                        var server = game.getSingleplayerServer();
                        var id = game.player.getUUID();
                        boolean powered = surfaceView == 8;
                        server.execute(() -> {
                            var player = server.getPlayerList().getPlayer(id);
                            var level = player.level();
                            var start = new net.minecraft.core.BlockPos(120,253,0);
                            if (powered) {
                                level.setBlock(start.offset(1,-1,4),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),3);
                                return;
                            }
                            for (int x=-4; x<=8; x++) for (int z=-3; z<=10; z++)
                                level.setBlock(start.offset(x,-1,z),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),2);
                            for (int i=0; i<5; i++) {
                                level.setBlock(start.east(i),com.mfqm.morefunquicksandmod.gameplay.MediumReactions.block("hardened_clay",i),3);
                                if (i<3) {
                                    level.setBlock(start.offset(1+i,0,2),com.mfqm.morefunquicksandmod.gameplay.MediumReactions.block("soft_gravel",i),3);
                                    level.setBlock(start.offset(1+i,0,4),com.mfqm.morefunquicksandmod.gameplay.MediumReactions.block("sandstone_trap",i),3);
                                }
                            }
                            level.setBlock(start.south(4),net.minecraft.world.level.block.Blocks.SANDSTONE.defaultBlockState(),3);
                            level.setBlock(start.offset(2,4,8),net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState(),3);
                            player.teleportTo(level,122.5,258,8.5,java.util.Set.of(),180,45,false);
                        });
                    } else if (surfaceView >= 9 && surfaceView <= 11) {
                        var server = game.getSingleplayerServer();
                        var id = game.player.getUUID();
                        int view = surfaceView - 9;
                        server.execute(() -> LegacyTextureChecks.preview(server.getPlayerList().getPlayer(id),view));
                    } else if (surfaceView == 12) {
                        var editor = new EyeScreen(game.player.getSkin().body().texturePath());
                        game.setScreen(editor);
                        editor.checkSelection();
                    } else if (surfaceView == 13) {
                        game.setScreen(null);
                        game.options.hideGui = true;
                        surfaceView = -1;
                        prepareTextureScene(game);
                    }
                }));
    }

    private static void prepareTextureScene(Minecraft game) {
        var server=game.getSingleplayerServer();
        if(server==null || game.player==null){game.stop();return;}
        var playerId=game.player.getUUID();
        game.options.hideGui=true;
        game.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        preview=true;
        server.execute(() -> {
            try {
                var player=server.getPlayerList().getPlayer(playerId);
                if(player==null)throw new IllegalStateException("missing preview player");
                var level=player.level();
                level.setDayTime(6000);
                level.setWeatherParameters(6000,0,false,false);
                String[] materials={"mud","mire","moor","tar","honey","bog"};
                for(int n=0;n<materials.length;n++) {
                    int x=n%3*8,z=n/3*8;
                    var block=ModBlocks.byId(materials[n]).defaultBlockState();
                    if(block.hasProperty(com.mfqm.morefunquicksandmod.block.LegacyStateBlock.VARIANT))
                        block=block.setValue(com.mfqm.morefunquicksandmod.block.LegacyStateBlock.VARIANT,materials[n].equals("mire")?5:0);
                    for(int dx=0;dx<7;dx++)for(int dz=0;dz<7;dz++) {
                        var at=new net.minecraft.core.BlockPos(x+dx,253,z+dz);
                        level.getChunk(at);
                        for(int up=0;up<7;up++)level.setBlock(at.above(up),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),2);
                        level.setBlock(at.below(),((dx+dz)%2==0?net.minecraft.world.level.block.Blocks.WHITE_CONCRETE:net.minecraft.world.level.block.Blocks.GRAY_CONCRETE).defaultBlockState(),2);
                        boolean border=dx==0||dx==6||dz==0||dz==6;
                        level.setBlock(at,border?net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState():block,2);
                    }
                    // A lower terrace provides a real source-to-flowing junction for each fluid pool.
                    if(!block.getFluidState().isEmpty()) {
                        var outlet=new net.minecraft.core.BlockPos(x+3,253,z+6);
                        level.setBlock(outlet,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
                        for(int distance=1;distance<=3;distance++) {
                            var lower=outlet.offset(0,-1,distance);
                            level.setBlock(lower.below(),net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState(),2);
                        }
                    }
                }
                player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                player.teleportTo(level,11,276,-22,java.util.Set.of(),0,39,false);
                sceneBuilt=true;
            } catch(Throwable failure) {
                MFQM.LOGGER.error("MFQM_CLIENT_CHECKS_FAILED texture scene",failure);
                game.execute(game::stop);
            }
        });
    }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException("Client port validation failed: " + message); }
    private ClientPortChecks() {}
}
