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

/** Crazy Diamond's entity and its OP command (2.168.0): the figure to look at the model in the game. */
public final class CrazyDiamond {
    public static EntityType<CrazyDiamondEntity> TYPE;
    private CrazyDiamond(){}
    public static void initialize(){
        TYPE=Registry.register(Registries.ENTITY_TYPE,CelestialFall.id("crazy_diamond"),FabricEntityTypeBuilder.<CrazyDiamondEntity>create(SpawnGroup.MISC,CrazyDiamondEntity::new)
            .dimensions(EntityDimensions.fixed(.95f,2.35f)).trackRangeBlocks(96).trackedUpdateRate(20).build());
        FabricDefaultAttributeRegistry.register(TYPE,CrazyDiamondEntity.attributes());
    }
    /**
     * "/botand diamond" summons the figure three blocks ahead, facing you, floating at rest; "/botand diamond hero" in the
     * pose it strikes, "/botand diamond stand" standing straight, "/botand diamond summon" curled up as it comes out of its
     * user; (2.229.0) with a skin's name after the stance ("/botand diamond idle pixel") in that skin (StandSkins);
     * "/botand diamond clear" removes the figures within 32 blocks.
     */
    public static LiteralArgumentBuilder<ServerCommandSource> commands(){
        var root=literal("diamond").requires(source->source.hasPermissionLevel(2)).executes(c->summon(c.getSource(),0,0));
        var skins=StandSkins.of("crazy_diamond");
        for(int i=0;i<CrazyDiamondStance.FIGURES;i++){
            int stance=i;var node=literal(CrazyDiamondStance.NAMES.get(i)).executes(c->summon(c.getSource(),stance,0));
            for(int k=0;k<skins.size();k++){int skin=k;node.then(literal(skins.get(k)).executes(c->summon(c.getSource(),stance,skin)));}
            root.then(node);
        }
        root.then(literal("clear").executes(c->clear(c.getSource())));
        return root;
    }
    private static int summon(ServerCommandSource source,int stance,int skin){
        var world=source.getWorld();var figure=TYPE.create(world);if(figure==null)return 0;
        Vec3d at=source.getPosition().add(Vec3d.fromPolar(0,source.getRotation().y).multiply(3));float yaw=source.getRotation().y+180;
        figure.refreshPositionAndAngles(at.x,at.y,at.z,yaw,0);figure.setHeadYaw(yaw);figure.setBodyYaw(yaw);figure.setStance(stance);figure.setSkin(skin);
        if(!world.spawnEntity(figure))return 0;
        source.sendFeedback(()->Text.translatable("message.botand.diamond_spawned",figure.getName()),true);return 1;
    }
    private static int clear(ServerCommandSource source){
        var figures=source.getWorld().getEntitiesByClass(CrazyDiamondEntity.class,new Box(source.getPosition(),source.getPosition()).expand(32),e->true);
        figures.forEach(Entity::discard);
        source.sendFeedback(()->Text.translatable("message.botand.diamond_cleared",figures.size()),true);return figures.size();
    }
}
