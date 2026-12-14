package dev.golem.core.computer;

//? if computercraft {
import dan200.computercraft.api.lua.IArguments;
import dan200.computercraft.api.lua.ILuaContext;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IDynamicPeripheral;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.peripheral.NotAttachedException;
import dev.golem.core.world.Regions;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

/**
 * A {@link ComputerComponent} as a CC: Tweaked peripheral. Main-thread methods wait for the server thread
 * ({@code executeMainThreadTask}), or hosted for the region owning the block ({@link Regions#onOwner}); the rest run on the computer's thread. Made per lookup and equal by target and
 * type, which is what CC compares when a neighbour changes.
 */
public class ComputerCraftPeripheral implements IDynamicPeripheral {

    private static final String TASK_EVENT = "golem_task";
    private static final AtomicLong TASK_IDS = new AtomicLong();

    private final ComputerComponent component;
    private final ComponentMethods methods;

    protected ComputerCraftPeripheral(ComputerComponent component) {
        this.component = component;
        this.methods = component.methods();
    }

    static @Nullable IPeripheral of(@Nullable ComputerComponent component) {
        if (component == null) return null;
        //? if opencomputers {
        /*if (Computers.openComputers()) return new dev.golem.core.opencomputers.UnbridgedPeripheral(component);
        *///?}
        return new ComputerCraftPeripheral(component);
    }

    public final ComputerComponent component() {
        return component;
    }

    @Override
    public String[] getMethodNames() {
        return methods.names();
    }

    @Override
    public MethodResult callMethod(IComputerAccess computer, ILuaContext context, int method, IArguments arguments)
            throws LuaException {
        if (method < 0 || method >= methods.size()) throw new LuaException("No such method");
        Object[] raw = arguments.getAll();
        if (methods.mainThread(method)) {
            if (Regions.hosted() && component.target() instanceof BlockEntity be && be.getLevel() instanceof ServerLevel level) {
                return onOwner(computer, level, be.getBlockPos(), method, raw);
            }
            return context.executeMainThreadTask(() -> call(method, raw));
        }
        Object[] values = call(method, raw);
        return values == null ? MethodResult.of() : MethodResult.of(values);
    }

    /** Result returns as an event: neither main nor the computer thread waits on the owning region. */
    private MethodResult onOwner(IComputerAccess computer, ServerLevel level, BlockPos pos, int method, Object[] raw) {
        long id = TASK_IDS.incrementAndGet();
        Regions.onOwner(level, pos, () -> {
            Object[] reply;
            try {
                Object[] values = call(method, raw);
                int count = values == null ? 0 : values.length;
                reply = new Object[2 + count];
                reply[0] = id;
                reply[1] = true;
                if (count > 0) System.arraycopy(values, 0, reply, 2, count);
            } catch (LuaException e) {
                reply = new Object[] {id, false, e.getMessage()};
            }
            try {
                computer.queueEvent(TASK_EVENT, reply);
            } catch (NotAttachedException ignored) {
                // detached before the task ran; no waiter
            }
        });
        return pullReply(id);
    }

    private static MethodResult pullReply(long id) {
        return MethodResult.pullEvent(TASK_EVENT, event -> {
            if (event.length < 3 || !(event[1] instanceof Number n) || n.longValue() != id) return pullReply(id);
            if (Boolean.TRUE.equals(event[2])) return MethodResult.of(Arrays.copyOfRange(event, 3, event.length));
            throw new LuaException(String.valueOf(event.length > 3 ? event[3] : null));
        });
    }

    private @Nullable Object[] call(int method, Object[] arguments) throws LuaException {
        try {
            return methods.call(component, method, arguments);
        } catch (IllegalArgumentException e) {
            throw new LuaException(e.getMessage());
        }
    }

    @Override
    public String getType() {
        return component.type();
    }

    @Override
    public Object getTarget() {
        return component.target();
    }

    @Override
    public final boolean equals(@Nullable IPeripheral other) {
        return other instanceof ComputerCraftPeripheral peripheral
                && peripheral.component.target() == component.target()
                && peripheral.component.type().equals(component.type());
    }
}
//?}
