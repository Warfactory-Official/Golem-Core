package dev.golem.probe;

import dev.golem.core.registry.BlockEntities;
import dev.golem.core.registry.DeferredRegister;
import dev.golem.core.registry.RegistryObject;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** A gem-declared block entity, drawn by {@code ProbeGemRenderer} alone (harness scenario ProbeGemMachine). */
public final class ProbeGem {

    private ProbeGem() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ProbeEntry.MOD_ID);
    private static final DeferredRegister.BlockEntityTypes BLOCK_ENTITIES =
            DeferredRegister.createBlockEntityTypes(ProbeEntry.MOD_ID);

    public static final RegistryObject<Machine> BLOCK =
            BLOCKS.registerBlock("probe_gem", Machine::new, BlockBehaviour.Properties::noOcclusion);
    public static final RegistryObject<BlockEntityType<Entity>> TYPE =
            BLOCK_ENTITIES.register("probe_gem", () -> BlockEntities.type(Entity::new, BLOCK.get()));

    public static void init() {}

    public static final class Machine extends Block implements EntityBlock {

        Machine(Properties properties) {
            super(properties);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Entity(pos, state);
        }

        @Override
        protected RenderShape getRenderShape(BlockState state) {
            return RenderShape.INVISIBLE;
        }
    }

    public static final class Entity extends BlockEntity {

        Entity(BlockPos pos, BlockState state) {
            super(TYPE.get(), pos, state);
        }
    }
}
