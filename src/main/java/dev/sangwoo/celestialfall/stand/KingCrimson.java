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

/** King Crimson's entity and its OP command (2.225.0): the figure to look at the model in the game. */
public final class KingCrimson {
    public static EntityType<KingCrimsonEntity> TYPE;
    private KingCrimson(){}
    public static void initialize(){
        TYPE=Registry.register(Registries.ENTITY_TYPE,CelestialFall.id("king_crimson"),FabricEntityTypeBuilder.<KingCrimsonEntity>create(SpawnGroup.MISC,KingCrimsonEntity::new)
            .dimensions(EntityDimensions.fixed(.95f,2.35f)).trackRangeBlocks(96).trackedUpdateRate(20).build());
        FabricDefaultAttributeRegistry.register(TYPE,KingCrimsonEntity.attributes());
    }
    /**
     * "/botand crimson" summons the figure three blocks ahead, facing you: it comes out as a stand does and floats at rest
     * (2.232.0); "/botand crimson stand" standing straight, "/botand crimson summon" curled up as it comes out of its user,
     * "/botand crimson hero" in the emperor's pose; "/botand crimson clear" removes the figures within 32 blocks.
     */
    public static LiteralArgumentBuilder<ServerCommandSource> commands(){
        var root=literal("crimson").requires(source->source.hasPermissionLevel(2)).executes(c->summon(c.getSource(),0));
        for(int i=0;i<KingCrimsonStance.FIGURES;i++){int stance=i;root.then(literal(KingCrimsonStance.NAMES.get(i)).executes(c->summon(c.getSource(),stance)));}
        root.then(literal("clear").executes(c->clear(c.getSource())));
        return root;
    }
    private static int summon(ServerCommandSource source,int stance){
        var world=source.getWorld();var figure=TYPE.create(world);if(figure==null)return 0;
        Vec3d at=source.getPosition().add(Vec3d.fromPolar(0,source.getRotation().y).multiply(3));float yaw=source.getRotation().y+180;
        figure.refreshPositionAndAngles(at.x,at.y,at.z,yaw,0);figure.setHeadYaw(yaw);figure.setBodyYaw(yaw);figure.setStance(stance);figure.setFresh(true);
        if(!world.spawnEntity(figure))return 0;
        source.sendFeedback(()->Text.translatable("message.botand.crimson_spawned",figure.getName()),true);return 1;
    }
    private static int clear(ServerCommandSource source){
        var figures=source.getWorld().getEntitiesByClass(KingCrimsonEntity.class,new Box(source.getPosition(),source.getPosition()).expand(32),e->true);
        figures.forEach(Entity::discard);
        source.sendFeedback(()->Text.translatable("message.botand.crimson_cleared",figures.size()),true);return figures.size();
    }
}
