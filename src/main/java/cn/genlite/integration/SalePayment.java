package cn.genlite.integration;

import cn.genlite.domain.Sale;
import java.math.BigDecimal;
import java.util.concurrent.*;

/** Called on global owner. UNKNOWN includes every ambiguous exception or partial response. */
public interface SalePayment {
    enum Result { SUCCESS, REJECTED, UNKNOWN }
    boolean supports(BigDecimal amount);
    Result deposit(Sale sale) throws Exception;
    /** Async providers override this; callers never wait on the ownership thread. */
    default CompletionStage<Result> depositAsync(Sale sale) throws Exception {
        return CompletableFuture.completedFuture(deposit(sale));
    }
}
