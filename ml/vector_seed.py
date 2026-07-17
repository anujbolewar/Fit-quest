"""
vector_seed.py — Run once to seed the vector DB tables in Supabase.
Embeds all coaching content and inserts with pgvector embeddings.

Usage: python vector_seed.py
"""

import os
from dotenv import load_dotenv
load_dotenv()

from sentence_transformers import SentenceTransformer
from supabase import create_client

print("Loading embedding model...")
model = SentenceTransformer("all-MiniLM-L6-v2")
client = create_client(os.environ["SUPABASE_URL"], os.environ["SUPABASE_SERVICE_KEY"])

def embed(text: str) -> list:
    return model.encode(text, normalize_embeddings=True).tolist()


# ── Coaching Personas ─────────────────────────────────────────────────────

PERSONAS = [
    {
        "label": "beginner",
        "description": "New to fitness. Needs encouragement, simple wins, and low-pressure tone. Celebrate small progress. Never make them feel behind.",
        "situation_tags": ["low_steps", "first_goal", "short_streak"],
    },
    {
        "label": "intermediate",
        "description": "Consistent exerciser building habits. Responds to progress tracking and streak protection. Balanced tone — supportive but direct.",
        "situation_tags": ["streak_risk", "near_goal", "milestone"],
    },
    {
        "label": "runner",
        "description": "Performance-focused. Wants data, pace, efficiency. Minimal fluff. Speak in metrics. Respect their expertise.",
        "situation_tags": ["cadence_drop", "milestone", "goal_achieved"],
    },
    {
        "label": "explorer",
        "description": "Motivated by discovery and territory. Hex entries are exciting. Frame movement as exploration, not exercise.",
        "situation_tags": ["hex_entry", "new_area", "territory"],
    },
    {
        "label": "competitor",
        "description": "Driven by rankings and beating others. Respond to competitive framing. Use urgency and comparison.",
        "situation_tags": ["milestone", "goal_achieved", "streak"],
    },
]

print("Seeding coaching_personas...")
for p in PERSONAS:
    text = f"{p['label']} persona. {p['description']}"
    client.table("coaching_personas").upsert({
        "label": p["label"],
        "description": p["description"],
        "situation_tags": p["situation_tags"],
        "embedding": embed(text),
    }).execute()
print(f"  ✓ {len(PERSONAS)} personas")


# ── Motivation Styles ─────────────────────────────────────────────────────

MOTIVATION_STYLES = [
    {
        "label": "achievement",
        "description": "Driven by completing goals and hitting targets. Respond to progress metrics and finish lines.",
        "best_for": ["near_goal", "goal_achieved", "milestone"],
        "avoid_for": ["hex_entry"],
    },
    {
        "label": "autonomy",
        "description": "Motivated by personal choice and self-direction. Frame actions as their decision, not obligation.",
        "best_for": ["streak_risk", "cadence_drop"],
        "avoid_for": [],
    },
    {
        "label": "social",
        "description": "Energized by community and shared experience. Reference others, territory ownership, collective progress.",
        "best_for": ["hex_entry", "milestone"],
        "avoid_for": ["cadence_drop"],
    },
    {
        "label": "mastery",
        "description": "Wants to improve skills and technique. Respond to form, efficiency, and getting better.",
        "best_for": ["cadence_drop", "milestone"],
        "avoid_for": [],
    },
    {
        "label": "purpose",
        "description": "Motivated by meaning beyond the activity. Connect movement to bigger life goals.",
        "best_for": ["streak_risk", "goal_achieved"],
        "avoid_for": [],
    },
]

print("Seeding motivation_styles...")
for m in MOTIVATION_STYLES:
    text = f"{m['label']} motivation. {m['description']}"
    client.table("motivation_styles").upsert({
        "label": m["label"],
        "description": m["description"],
        "best_for": m["best_for"],
        "avoid_for": m["avoid_for"],
        "embedding": embed(text),
    }).execute()
print(f"  ✓ {len(MOTIVATION_STYLES)} motivation styles")


# ── Psych Guidelines ──────────────────────────────────────────────────────

PSYCH_GUIDELINES = [
    {
        "principle": "implementation_intention",
        "description": "Specific if-then plans dramatically increase follow-through.",
        "application": "Give a concrete next action tied to a specific moment. 'Take 80 more steps before you sit down.'",
    },
    {
        "principle": "loss_aversion",
        "description": "People are more motivated by avoiding loss than gaining equivalent reward.",
        "application": "Frame inaction as losing something already earned. Streak, territory, progress.",
    },
    {
        "principle": "social_proof",
        "description": "People follow what others in their group do.",
        "application": "Reference what active users in their area are doing. Territory ownership.",
    },
    {
        "principle": "progress_principle",
        "description": "Small wins create momentum. Visible progress is intrinsically motivating.",
        "application": "Highlight how close they are to the next milestone. Make progress feel real.",
    },
    {
        "principle": "identity_based",
        "description": "Behavior aligned with self-identity is more sustainable.",
        "application": "Reinforce their identity as an active person. 'This is what you do.'",
    },
    {
        "principle": "autonomy_support",
        "description": "Offering choice increases intrinsic motivation.",
        "application": "Frame the action as their choice. Avoid commands. 'You could...' or 'Up to you.'",
    },
]

print("Seeding psych_guidelines...")
for g in PSYCH_GUIDELINES:
    text = f"{g['principle']}. {g['description']} {g['application']}"
    client.table("psych_guidelines").upsert({
        "principle": g["principle"],
        "description": g["description"],
        "application": g["application"],
        "embedding": embed(text),
    }).execute()
print(f"  ✓ {len(PSYCH_GUIDELINES)} psych guidelines")


# ── Situation Examples ────────────────────────────────────────────────────

SITUATION_EXAMPLES = [
    {
        "situation": "runner persona. Trigger: NEAR_GOAL. Streak: 12 days. Steps today: 7870 of 8000 goal. Steps remaining: 130. Active session in progress.",
        "message": "130 steps. You've done 7870 — finish it.",
        "why": "Direct, metric-focused, no fluff. Runner persona.",
        "worked": True,
    },
    {
        "situation": "beginner persona. Trigger: NEAR_GOAL. Streak: 3 days. Steps today: 5850 of 6000 goal. Steps remaining: 150.",
        "message": "150 steps away. That's one lap around the block.",
        "why": "Concrete micro-action. Beginner needs tangible framing.",
        "worked": True,
    },
    {
        "situation": "intermediate persona. Trigger: STREAK_RISK. Streak: 7 days. Steps today: 0. Evening.",
        "message": "Seven days on the line. Ten minutes outside protects it.",
        "why": "Loss aversion. Specific time investment. Not preachy.",
        "worked": True,
    },
    {
        "situation": "explorer persona. Trigger: HEX_ENTRY. Hex entered: riverside park. Visited 0 times before.",
        "message": "First time here. This hex is yours now.",
        "why": "Territory ownership framing. Explorer persona.",
        "worked": True,
    },
    {
        "situation": "runner persona. Trigger: CADENCE_DROP. Current cadence: 72 spm. Streak: 5 days.",
        "message": "Cadence at 72. Shorten your stride and bring it back up.",
        "why": "Technical cue. Runner wants form feedback, not motivation.",
        "worked": True,
    },
    {
        "situation": "competitor persona. Trigger: MILESTONE. Steps today: 10000. Streak: 14 days.",
        "message": "10k done. Most people stopped at 8.",
        "why": "Social comparison. Competitor persona responds to outperforming others.",
        "worked": True,
    },
    {
        "situation": "intermediate persona. Trigger: GOAL_ACHIEVED. Streak: 21 days. Steps today: 8200.",
        "message": "Goal done. Three weeks straight.",
        "why": "Acknowledge streak milestone. No over-celebration.",
        "worked": True,
    },
    {
        "situation": "beginner persona. Trigger: GOAL_ACHIEVED. Streak: 1 days. Steps today: 6100.",
        "message": "You hit it. First one is the hardest.",
        "why": "Validate the win. Beginner needs acknowledgment.",
        "worked": True,
    },
]

print("Seeding situation_examples...")
for ex in SITUATION_EXAMPLES:
    client.table("situation_examples").upsert({
        "situation": ex["situation"],
        "message": ex["message"],
        "why": ex["why"],
        "worked": ex["worked"],
        "embedding": embed(ex["situation"]),
    }).execute()
print(f"  ✓ {len(SITUATION_EXAMPLES)} situation examples")

print("\nSeed complete. Vector DB is ready.")
