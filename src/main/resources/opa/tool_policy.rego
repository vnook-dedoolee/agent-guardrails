# OPA-политика для контроля вызова инструментов агентом.
# Хранится в БД или файловой системе, меняется без пересборки.

package guardrails.tool

# Разрешить вызов, если инструмент в allowlist И категория не заблокирована

import data.guardrails.policy

allow {
    tool := input.tool
    tool_allowed[tool]
    not category_blocked[policy.categories[tool]]
}

tool_allowed[tool] = true {
    policy.tools[tool]
}

category_blocked[cat] = true {
    policy.blocked_categories[cat]
}

# Требуется ли подтверждение человека

requires_approval {
    cat := policy.categories[input.tool]
    policy.approval_required[cat]
}

# Лимит параметров

max_parameters {
    count(input.params) <= policy.max_parameters
}
