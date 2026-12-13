package dev.golem.core.platform;

//? if forge {
/*import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import org.jspecify.annotations.Nullable;

/^*
 * What one Golem capability provider issued for one block entity on Forge: an optional per side, reused while its
 * handler is live. A holder's invalidation listener therefore hears of a handler that retired, of
 * {@code Capabilities.invalidate} and of the block entity's own removal, and a holder that asks on every tick does not
 * pile up optionals.
 ^/
public final class ForgeIssuedCapabilities {

    // Weak keys: an entry goes with its block entity. The sets themselves are held by the providers, which hang off the
    // block entity's capability dispatcher, so the map refers to them weakly too.
    private static final Map<BlockEntity, List<WeakReference<ForgeIssuedCapabilities>>> ALL = new WeakHashMap<>();

    private final LazyOptional<?>[] optionals = new LazyOptional<?>[7];
    private final Object[] handlers = new Object[7];

    private ForgeIssuedCapabilities() {}

    /^* The set for the block entity {@code event} attaches to; Forge's invalidation of its capabilities empties it. ^/
    public static ForgeIssuedCapabilities attach(AttachCapabilitiesEvent<BlockEntity> event) {
        ForgeIssuedCapabilities issued = new ForgeIssuedCapabilities();
        synchronized (ALL) {
            ALL.computeIfAbsent(event.getObject(), be -> new ArrayList<>(3)).add(new WeakReference<>(issued));
        }
        event.addListener(issued::invalidateAll);
        return issued;
    }

    /^* Invalidates everything Golem issued for {@code be}. ^/
    public static void invalidate(BlockEntity be) {
        List<WeakReference<ForgeIssuedCapabilities>> sets;
        synchronized (ALL) {
            sets = ALL.get(be);
            if (sets == null) return;
            sets = List.copyOf(sets);
        }
        for (WeakReference<ForgeIssuedCapabilities> set : sets) {
            ForgeIssuedCapabilities issued = set.get();
            if (issued != null) issued.invalidateAll();
        }
    }

    /^*
     * The optional for {@code side}: the one issued before while {@code live} accepts its handler, otherwise one for
     * what {@code resolve} answers now (empty for null), after the old one's holders are told.
     ^/
    @SuppressWarnings("unchecked")
    public synchronized <H, T> LazyOptional<T> get(@Nullable Direction side, Predicate<H> live,
                                                   Supplier<@Nullable H> resolve) {
        int at = side == null ? 6 : side.get3DDataValue();
        if (optionals[at] != null) {
            if (live.test((H) handlers[at])) return optionals[at].cast();
            drop(at);
            // a holder told of the drop may have asked again and published the replacement it now listens to
            if (optionals[at] != null) return optionals[at].cast();
        }
        H handler = resolve.get();
        if (handler == null) return LazyOptional.empty();
        LazyOptional<H> optional = LazyOptional.of(() -> handler);
        handlers[at] = handler;
        optionals[at] = optional;
        return optional.cast();
    }

    private synchronized void invalidateAll() {
        for (int at = 0; at < optionals.length; at++) if (optionals[at] != null) drop(at);
    }

    /^* Forgets before telling the holders, since a holder's listener may ask again at once. ^/
    private void drop(int at) {
        LazyOptional<?> old = optionals[at];
        optionals[at] = null;
        handlers[at] = null;
        old.invalidate();
    }
}
*///?}
