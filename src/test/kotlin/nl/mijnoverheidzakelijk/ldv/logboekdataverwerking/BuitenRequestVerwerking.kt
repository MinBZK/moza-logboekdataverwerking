package nl.mijnoverheidzakelijk.ldv.logboekdataverwerking

import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.context.control.ActivateRequestContext
import jakarta.inject.Inject

/** A `@Logboek` verwerking on a plain CDI bean, as a worker or scheduler calls it: no REST request. */
@ApplicationScoped
class BuitenRequestVerwerking {

    @Inject
    lateinit var logboekContext: LogboekContext

    @ActivateRequestContext
    @Logboek(name = "taak", processingActivityId = "https://example.org/verwerkingsactiviteiten/taak")
    fun voerUit(): String {
        logboekContext.dataSubjectId = "123456789"
        logboekContext.dataSubjectType = "bsn"
        return "ok"
    }

    /** One task of a run that handles several; a task without betrokkene sets none. */
    @ActivateRequestContext
    @Logboek(name = "taak", processingActivityId = "https://example.org/verwerkingsactiviteiten/taak")
    fun voerUit(betrokkeneId: String?) {
        if (betrokkeneId != null) {
            logboekContext.dataSubjectId = betrokkeneId
            logboekContext.dataSubjectType = "bsn"
        }
    }
}
