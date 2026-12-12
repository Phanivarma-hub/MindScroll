"""Small shared helpers for the MindScroll dataset scripts.

Standard library only. No installs needed.
"""

from __future__ import annotations

import json
import os
import re
import statistics

# Text that the Instagram UI puts on screen. It is not content the user chose.
UI_BLACKLIST = {
    "reels", "reel", "friends", "follow", "following", "followers", "translate",
    "translation", "reply", "likes", "like", "liked", "comment", "comments",
    "share", "send", "save", "saved", "views", "view", "story", "stories",
    "unseen", "seen", "more", "watch", "audio", "original", "suggested",
    "sponsored", "explore", "search", "home", "profile", "settings", "message",
    "messages", "threads", "notifications", "activity", "see", "all", "the",
    "and", "for", "you", "your", "with", "this", "that", "from", "was", "are",
    "has", "have", "his", "her", "its", "not", "but", "can", "will", "just",
    "now", "new", "one", "two", "get", "out", "how", "why", "who", "what",
    "when", "where", "who", "him", "she", "they", "them", "our", "their",
    "also", "very", "much", "about", "into", "than", "then", "there", "these",
    "those", "been", "were", "did", "does", "doing", "done", "would", "could",
    "should", "may", "might", "must", "shall", "am", "is", "it", "of", "on",
    "in", "to", "as", "at", "be", "by", "or", "if", "no", "so", "up", "do",
    "an", "we", "he", "us", "my", "me", "go", "got", "off", "own", "too",
    "via", "per", "yet", "yes", "okay", "ok", "hi", "hey", "lol", "omg",
    "wtf", "bruh", "bro", "sir", "madam", "please", "pls", "thanks", "thank",
    "subscribe", "channel", "link", "bio", "dm", "click", "tap", "swipe",
    "video", "videos", "photo", "photos", "image", "clip", "clips", "full",
    "part", "ep", "episode", "series", "watch", "watching", "trending",
    "viral", "fyp", "foryou", "foryoupage", "explorepage", "instagood",
    "reelitfeelit", "reelsindia", "instadaily", "photooftheday", "love",
    "instagram", "facebook", "youtube", "whatsapp", "google",
}

# Plain English filler that survives the UI filter. None of it names a topic.
_GENERIC = """
day days others none make made know best content open tag back first group only
still right left time after before other even three never someone every sent
explain answer theme single life pro interested followed follow unfollow
need needs needed want wants much many most less least really thing things
part parts full see seen look looks looking good great bad better worse new old
big small long short people person man woman boy girl guys dude bro sis
others day still five four two one day today tomorrow yesterday
watch watched video videos reel reels comment comments share shared save saved
today week month year hour minute second minutes seconds
""".split()
# Filler from Telugu and Hindi written in Latin letters. Grammar, not topics.
_TELUGU_FILLER = """
anthey ayipoindhi ayipoyindhi chese chesadu cheppachu cheppandi cheppadu lope
thappu edho ani aee adhi emo kadha enti ela unte vachi vellu gurinchi kosam
kuda matrame chala baga bagundi ledu undi unnaru chesam cheddam ra ro guru
ga ki ku lu le lo ni nu na nu tho thone kani kabbati appudu ippudu
hai hai naa nee mee vadu valla kuda chudu chusara chusara
""".split()
UI_BLACKLIST.update(_TELUGU_FILLER)

UI_BLACKLIST.update(_GENERIC)

# Topic word lists. English plus common Telugu and Hindi written in Latin letters,
# because the collected data contains them (vizag, kalamandir, chese, ...).
# This is used by the analysis scripts only. What the app ships is a separate decision.
LEXICON = {
    "tech": [
        "code", "coding", "programming", "programmer", "developer", "software",
        "linux", "cybersecurity", "cyber", "security", "hacker", "hacking",
        "python", "java", "kotlin", "javascript", "devops", "cloud", "docker",
        "git", "github", "react", "nodejs", "database", "server", "api",
        "smartphone", "smartphones", "iphone", "android", "laptop", "computer",
        "gadget", "gadgets", "processor", "chipset", "snapdragon", "motorola",
        "samsung", "oneplus", "xiaomi", "realme", "agentic", "artificial",
        "chatgpt", "robotics", "engineer", "engineering", "technology",
        "nvidia", "amd", "intel", "qualcomm", "macbook", "monitor", "gpu",
        "cpu", "keyboard", "router", "wifi", "display", "camera", "battery",
        "charging", "debugging", "backend", "frontend", "kubernetes",
        "terminal", "commandline", "algorithm", "dataset", "neural",
    ],
    "gaming": [
        "game", "games", "gaming", "gamer", "gamers", "gameplay", "gta",
        "minecraft", "pubg", "bgmi", "freefire", "valorant", "xbox",
        "playstation", "steam", "simulator", "esports", "fortnite", "clash",
        "callofduty", "godofwar", "spiderman",
    ],
    "food": [
        "food", "foodie", "recipe", "recipes", "cooking", "cook", "kitchen",
        "biryani", "burger", "pizza", "chicken", "paneer", "dosa", "idli",
        "bajji", "samosa", "sweets", "sweet", "restaurant", "coffee", "tea",
        "breakfast", "lunch", "dinner", "snacks", "streetfood", "eating",
        "tasty", "delicious", "chef", "baking", "cake", "chocolate",
    ],
    "comedy": [
        "comedy", "funny", "meme", "memes", "jokes", "joke", "laugh",
        "laughter", "prank", "pranks", "roast", "trolling", "standup",
        "sketch", "satire", "humour", "humor",
    ],
    "movies": [
        "movie", "movies", "film", "films", "trailer", "cinema", "actor",
        "actress", "netflix", "primevideo", "hotstar", "anime", "manga",
        "avengers", "thanos", "marvel", "dc", "doomsday", "review",
        "boxoffice", "teaser", "song", "songs", "music", "beats", "dj",
        "singer", "album", "concert", "melody", "lofi",
    ],
    "news": [
        "news", "vizag", "visakhapatnam", "beach", "government", "police",
        "accident", "politics", "election", "minister", "weather", "rain",
        "flood", "traffic", "city", "local", "village", "telangana",
        "andhra", "hyderabad", "vijayawada", "guntur", "tirupati",
    ],
    "sports": [
        "cricket", "kohli", "dhoni", "rohit", "match", "ipl", "football",
        "goals", "gym", "workout", "fitness", "bodybuilding", "cricketlover",
        "batting", "bowling", "worldcup", "olympics", "kabaddi", "badminton",
    ],
    "shopping": [
        "fashion", "dress", "dresses", "saree", "sarees", "kalamandir",
        "shopping", "offer", "offers", "sale", "discount", "deal", "deals",
        "amazon", "flipkart", "myntra", "meesho", "ajio", "store", "shop",
        "outfit", "style", "makeup", "skincare", "jewellery", "lehenga",
        "kurta", "shirt", "shoes", "watches", "handbag",
    ],
    "study": [
        "study", "studying", "exam", "exams", "college", "university",
        "semester", "tutorial", "course", "courses", "learn", "learning",
        "jobs", "job", "interview", "resume", "placement", "gate", "jee",
        "neet", "upsc", "ielts", "scholarship", "students", "student",
        "teacher", "school", "notes", "syllabus",
    ],
}

# category -> word, and word -> categories
WORD_TO_CATEGORIES: dict[str, list[str]] = {}
for _cat, _words in LEXICON.items():
    for _w in _words:
        WORD_TO_CATEGORIES.setdefault(_w, []).append(_cat)

LEX_WORDS_LONG = sorted(w for w in WORD_TO_CATEGORIES if len(w) >= 6)

TOKEN_RE = re.compile(r"[^\W\d_]{3,}", re.UNICODE)


def tokens(text: str) -> list[str]:
    """Lowercase words of 3+ letters. Digits and symbols are dropped."""
    return TOKEN_RE.findall(text.lower())


def within_one(a: str, b: str) -> bool:
    """True when the edit distance between a and b is at most 1."""
    if a == b:
        return True
    la, lb = len(a), len(b)
    if abs(la - lb) > 1:
        return False
    if la == lb:
        diff = 0
        for x, y in zip(a, b):
            if x != y:
                diff += 1
                if diff > 1:
                    return False
        return True
    # different length: b is one longer, or a is one longer
    if la > lb:
        a, b = b, a
    i = j = 0
    skipped = False
    while i < len(a) and j < len(b):
        if a[i] == b[j]:
            i += 1
            j += 1
            continue
        if skipped:
            return False
        skipped = True
        j += 1
    return True


def lexicon_hit(token: str) -> str | None:
    """Return the lexicon word this token matches, with OCR typo tolerance."""
    if token in WORD_TO_CATEGORIES:
        return token
    if len(token) < 6:
        return None
    for word in LEX_WORDS_LONG:
        if within_one(token, word):
            return word
    return None


def load_export(path: str) -> dict | None:
    try:
        with open(path, "r", encoding="utf-8") as fh:
            data = json.load(fh)
    except Exception:
        return None
    if not isinstance(data, dict) or not data.get("reelViews"):
        return None
    return data


def user_id_from_file(path: str) -> str:
    stem = os.path.splitext(os.path.basename(path))[0]
    stem = re.sub(r"[\s_\-]+", "_", stem.strip()).lower()
    stem = re.sub(r"_?\d+$", "", stem)
    return stem or "unknown"


def label_from_path(path: str) -> str:
    parts = [p.upper() for p in os.path.normpath(path).split(os.sep)]
    for name in ("ENGAGED", "DOOMED", "ENTIRE"):
        if name in parts:
            return name
    return "UNLABELED"


def median(values) -> float:
    values = list(values)
    return float(statistics.median(values)) if values else 0.0


def pct(part: int, whole: int) -> int:
    return int(round(100.0 * part / whole)) if whole else 0


def read_jsonl(path: str):
    with open(path, "r", encoding="utf-8") as fh:
        for line in fh:
            line = line.strip()
            if line:
                yield json.loads(line)


def write_json(path: str, obj) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(obj, fh, indent=2, ensure_ascii=False)
