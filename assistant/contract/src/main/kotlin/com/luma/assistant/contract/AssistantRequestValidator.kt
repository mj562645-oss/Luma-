package com.luma.assistant.contract

import com.luma.core.actions.ActionSensitivity
import com.luma.core.actions.ActionPolicy

/**
 * Validates an incoming [AssistantRequest] before it is turned into a domain action.
 *
 * Pure and side-effect free so both APKs run exactly the same checks, and so the rules
 * are unit tested rather than discovered by a malformed request on a device.
 *
 * Validation is deliberately conservative: a request that fails any rule is rejected
 * with a reason, never partially executed.
 */
object AssistantRequestValidator {

    /** Returns an empty list when the request is acceptable. */
    fun validate(request: AssistantRequest): List<String> {
        val errors = mutableListOf<String>()

        if (request.requestId.isBlank()) errors += "requestId must not be blank"

        if (request.contractVersion != AssistantContract.VERSION) {
            errors += "Unsupported contract version ${request.contractVersion} " +
                "(expected ${AssistantContract.VERSION})"
        }

        val lumaAction = request.toLumaAction()
        if (lumaAction == null && request.action != AssistantActionType.PING) {
            errors += "Action ${request.action.wireName} is missing required parameters"
            return errors
        }

        lumaAction?.let { action ->
            ActionPolicy.validate(action)?.let { errors += it }

            val needsConfirmation = ActionPolicy.sensitivityOf(action) == ActionSensitivity.SENSITIVE
            if (needsConfirmation && !request.confirmed) {
                errors += "Action ${request.action.wireName} requires explicit user confirmation"
            }
        }

        return errors
    }

    fun isValid(request: AssistantRequest): Boolean = validate(request).isEmpty()
}
