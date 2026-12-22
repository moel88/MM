package dev.sangwoo.celestialfall.stand;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.sangwoo.celestialfall.CelestialFall;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import static net.minecraft.server.command.CommandManager.literal;

/** Stone Free's entity and its OP command (2.189.0): the figure to look at in the game, in either of its skins (2.230.0). */
public final class StoneFree {
    public static EntityType<StoneFreeEntity> TYPE;
    private StoneFree(){}
    public static void initialize(){
        TYPE=Registry.register(Registries.ENTITY_TYPE,CelestialFall.id("stone_free"),FabricEntityTypeBuilder.<StoneFreeEntity>create(SpawnGroup.MISC,StoneFreeEntity::new)
            .dimensions(EntityDimensions.fixed(.95f,2.35f)).trackRangeBlocks(96).trackedUpdateRate(20).build());
        FabricDefaultAttributeRegistry.register(TYPE,StoneFreeEntity.attributes());
    }
    /**
     * "/botand stonefree" summons the figure three blocks ahead, facing you, standing as its model is built (it has no
     * stances); (2.230.0) with a skin's name ("/botand stonefree pixel") in that skin (StandSkins); "/botand stonefree
     * clear" removes the figures within 32 blocks.
     */
    public static LiteralArgumentBuilder<ServerCommandSource> commands(){
        var root=literal("stonefree").requires(source->source.hasPermissionLevel(2)).executes(c->summon(c.getSource(),0));
        var skins=StandSkins.of("stone_free");
        for(int k=0;k<skins.size();k++){int skin=k;root.then(literal(skins.get(k)).executes(c->summon(c.getSource(),skin)));}
        return root.then(literal("clear").executes(c->clear(c.getSource())));
    }
    private static int summon(ServerCommandSource source,int skin){
        var world=source.getWorld();var figure=TYPE.create(world);if(figure==null)return 0;
        Vec3d at=source.getPosition().add(Vec3d.fromPolar(0,source.getRotation().y).multiply(3));float yaw=source.getRotation().y+180;
        figure.refreshPositionAndAngles(at.x,at.y,at.z,yaw,0);figure.setHeadYaw(yaw);figure.setBodyYaw(yaw);figure.setSkin(skin);
        if(!world.spawnEntity(figure))return 0;
        source.sendFeedback(()->Text.translatable("message.botand.stone_free_spawned",figure.getName()),true);return 1;
    }
    private static int clear(ServerCommandSource source){
        var figures=source.getWorld().getEntitiesByClass(StoneFreeEntity.class,new Box(source.getPosition(),source.getPosition()).expand(32),e->true);
        figures.forEach(Entity::discard);
        source.sendFeedback(()->Text.translatable("message.botand.stone_free_cleared",figures.size()),true);return figures.size();
    }
}
