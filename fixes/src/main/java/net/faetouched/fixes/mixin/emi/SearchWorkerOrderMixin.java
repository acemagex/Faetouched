package net.faetouched.fixes.mixin.emi;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.faetouched.fixes.fix.emi.SearchOrder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code emi_search_order}: EMI's {@code EmiSearch$SearchWorker} runs one search per keystroke on
 * its own thread. EMI++ 2.1.0's {@code SearchWorkerMixin.afterSearch} (at the tail of {@code run()})
 * reads, regroups and writes back the shared {@code EmiSearch.stacks} with no lock and no check that
 * its worker is still the newest, so a slow early search could overwrite the last one's result.
 * Here every worker takes a ticket when built ({@code EmiSearch.search} builds them under a lock) and
 * the whole {@code run()}, EMI++'s tail included, waits its turn (see {@link SearchOrder}).
 */
@Mixin(targets = "dev.emi.emi.search.EmiSearch$SearchWorker", remap = false)
public abstract class SearchWorkerOrderMixin {

    @Unique
    private long faetouched_fixes$ticket;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void faetouched_fixes$takeTicket(CallbackInfo ci) {
        faetouched_fixes$ticket = SearchOrder.INSTANCE.take();
    }

    @WrapMethod(method = "run()V")
    private void faetouched_fixes$runInOrder(Operation<Void> original) {
        SearchOrder.INSTANCE.await(faetouched_fixes$ticket, SearchOrder.MAX_WAIT_MS);
        try {
            original.call();
        } finally {
            SearchOrder.INSTANCE.done(faetouched_fixes$ticket);
        }
    }
}
