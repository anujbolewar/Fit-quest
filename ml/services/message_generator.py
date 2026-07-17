"""
Assembles mega-prompt from RAG context + calls LLM.
Primary: Groq (llama-3.1-8b-instant)
Fallback 1: Gemini Flash 2.0
Fallback 2: Static per-trigger message
"""

import os
import logging
from typing import Optional

from groq import Groq
import google.generativeai as genai

logger = logging.getLogger(__name__)

_groq_client: Optional[Groq] = None
_gemini_ready = False


def _get_groq() -> Groq:
    global _groq_client
    if _groq_client is None:
        _groq_client = Groq(api_key=os.environ["GROQ_API_KEY"])
    return _groq_client


def _init_gemini():
    global _gemini_ready
    if not _gemini_ready and os.environ.get("GEMINI_API_KEY"):
        genai.configure(api_key=os.environ["GEMINI_API_KEY"])
        _gemini_ready = True


FALLBACK_MESSAGES = {
    "NEAR_GOAL":     "Almost there — keep moving.",
    "GOAL_ACHIEVED": "Goal hit. Well done today.",
    "HEX_ENTRY":     "New area unlocked. Keep exploring.",
    "STREAK_RISK":   "Your streak is on the line tonight.",
    "MILESTONE":     "Milestone reached. Strong work.",
    "CADENCE_DROP":  "Pace dropped — pick it back up.",
}

SYSTEM_PROMPT = """You are a voice coach for FitQuest, a territory-based fitness app.
Your job: deliver one spoken coaching message. It plays as audio through the user's phone.

Non-negotiable rules:
- Maximum 2 sentences. One is often better.
- No filler words. Never start with "Hey", "Great", "Wow", "Amazing", "Fantastic".
- No emojis, no markdown, no special characters.
- Speak directly — use "you", never the user's name.
- Output must sound natural when spoken aloud.
- End with a concrete micro-action only when it adds value.
- Match the persona tone exactly as instructed.
- Apply the psychology principle subtly — do not name it explicitly.
- Never mention the app name or refer to it as a game."""


def _assemble_prompt(trigger_name: str, event: dict, user: dict, rag: dict) -> str:
    steps_today = event.get("steps_today", 0)
    step_goal = event.get("step_goal", 8000)
    steps_remaining = max(0, step_goal - steps_today)
    streak = user.get("streak", 0)
    hex_name = event.get("hex_name", "a new area")

    from datetime import datetime
    hour = datetime.now().hour

    hard_data_parts = [
        f"Trigger: {trigger_name}",
        f"Steps today: {steps_today}/{step_goal}",
        f"Steps remaining: {steps_remaining}",
        f"Streak: {streak} days",
        f"Hour: {hour}:00",
    ]
    if trigger_name == "HEX_ENTRY":
        hex_visits = event.get("hex_visit_count", 0)
        hard_data_parts.append(f"Hex entered: {hex_name} (visited {hex_visits} times before)")
    if trigger_name == "CADENCE_DROP":
        hard_data_parts.append(f"Current cadence: {event.get('cadence_spm', 0)} spm")

    hard_data = "\n".join(f"  - {p}" for p in hard_data_parts)

    persona_block = ""
    if rag.get("persona"):
        p = rag["persona"]
        persona_block = f"Persona: {p['label']}\nCoaching style: {p['description'][:300]}"

    motivation_block = ""
    if rag.get("motivation_styles"):
        styles = rag["motivation_styles"]
        primary = styles[0]
        motivation_block = f"Primary motivation approach: {primary['label']}\n{primary['description'][:250]}"
        if len(styles) > 1:
            motivation_block += f"\nSecondary: {styles[1]['label']}"

    psych_block = ""
    if rag.get("psych_guidelines"):
        principles = rag["psych_guidelines"]
        primary = principles[0]
        psych_block = f"Apply this psychological principle (subtly, do not name it):\n{primary['application']}"

    examples_block = ""
    all_examples = []
    if rag.get("user_history"):
        all_examples.extend(rag["user_history"])
    if rag.get("situation_examples"):
        all_examples.extend(rag["situation_examples"])

    if all_examples:
        ex_lines = []
        for ex in all_examples[:2]:
            ex_lines.append(f'  Situation: {ex["situation"][:120]}')
            ex_lines.append(f'  Message: "{ex["message"]}"')
        examples_block = "Similar situations that worked:\n" + "\n".join(ex_lines)

    sections = [
        f"HARD DATA:\n{hard_data}",
        persona_block,
        motivation_block,
        psych_block,
        examples_block,
        "Generate the coaching message now. Output the message only — no preamble, no quotes.",
    ]

    return "\n\n".join(s for s in sections if s.strip())


def _call_groq(prompt: str) -> str:
    response = _get_groq().chat.completions.create(
        model="llama-3.1-8b-instant",
        messages=[
            {"role": "system", "content": SYSTEM_PROMPT},
            {"role": "user", "content": prompt},
        ],
        max_tokens=80,
        temperature=0.7,
    )
    return response.choices[0].message.content.strip()


def _call_gemini(prompt: str) -> str:
    _init_gemini()
    model = genai.GenerativeModel(
        model_name="gemini-2.0-flash",
        system_instruction=SYSTEM_PROMPT,
    )
    response = model.generate_content(
        prompt,
        generation_config=genai.GenerationConfig(max_output_tokens=80, temperature=0.7),
    )
    return response.text.strip()


def generate_message(trigger_name: str, event: dict, user: dict, rag: dict) -> tuple[str, str]:
    """Returns (message, source) where source is 'groq' | 'gemini' | 'fallback'."""
    prompt = _assemble_prompt(trigger_name, event, user, rag)

    try:
        msg = _call_groq(prompt)
        if msg:
            return msg, "groq"
    except Exception as e:
        logger.warning(f"Groq failed: {e}")

    try:
        msg = _call_gemini(prompt)
        if msg:
            return msg, "gemini"
    except Exception as e:
        logger.warning(f"Gemini failed: {e}")

    return FALLBACK_MESSAGES.get(trigger_name, "Keep going."), "fallback"
