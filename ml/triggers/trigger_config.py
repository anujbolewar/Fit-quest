"""
All trigger definitions.
priority: 1 = highest (fires first if multiple triggers fire simultaneously).
cooldown_minutes: per-trigger cooldown after firing.
"""

GLOBAL_COOLDOWN_MINUTES = 5

TRIGGERS = {
    "GOAL_ACHIEVED": {
        "priority": 1,
        "cooldown_minutes": 60,
        "description": "User hit their daily step goal",
    },
    "NEAR_GOAL": {
        "priority": 2,
        "cooldown_minutes": 30,
        "description": "Within 150 steps of goal",
    },
    "MILESTONE": {
        "priority": 3,
        "cooldown_minutes": 120,
        "description": "Hit a round number milestone (5k, 10k, 15k, 20k)",
    },
    "HEX_ENTRY": {
        "priority": 4,
        "cooldown_minutes": 15,
        "description": "User entered a new hex territory",
    },
    "CADENCE_DROP": {
        "priority": 5,
        "cooldown_minutes": 20,
        "description": "Cadence dropped 40%+ below session baseline",
    },
    "STREAK_RISK": {
        "priority": 6,
        "cooldown_minutes": 60,
        "description": "After 8pm with zero steps and active streak",
    },
}
