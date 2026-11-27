"""Render only validated decisions; labels stay in the original screen language."""
MESSAGES = {
    "en": {
        "GUIDE_TAP": "Try tapping “{}”.", "GUIDE_LONG_PRESS": "Press and hold “{}”.",
        "GUIDE_TYPE": "Enter your text in “{}”.", "GUIDE_SCROLL": "Scroll through “{}”.",
        "GUIDE_BACK": "Go back one screen.", "GUIDE_HOME": "Go to your home screen.",
        "ASK_CHOICE": "Which did you mean? {}", "ASK_CLARIFY": "Which visible control would you like to use?",
        "CHECK_SUCCESS": "Did that do what you wanted?", "WAIT": "Take your time.",
        "CANNOT_HELP": "I can’t identify a safe next step here.", "sensitive": "I’ll pause here to protect your privacy.",
    },
    "hi": {
        "GUIDE_TAP": "“{}” पर टैप करके देखें।", "GUIDE_LONG_PRESS": "“{}” को दबाकर रखें।",
        "GUIDE_TYPE": "“{}” में अपना टेक्स्ट लिखें।", "GUIDE_SCROLL": "“{}” में स्क्रॉल करें।",
        "GUIDE_BACK": "एक स्क्रीन पीछे जाएँ।", "GUIDE_HOME": "होम स्क्रीन पर जाएँ।",
        "ASK_CHOICE": "आप किसे चुनना चाहेंगे? {}", "ASK_CLARIFY": "आप स्क्रीन पर कौन सा विकल्प चुनना चाहेंगे?",
        "CHECK_SUCCESS": "क्या आपका काम हो गया?", "WAIT": "आराम से करें।",
        "CANNOT_HELP": "यहाँ अगला कदम समझ नहीं आ रहा है।", "sensitive": "आपकी गोपनीयता के लिए मैं यहाँ रुकता हूँ।",
    },
    "ta": {
        "GUIDE_TAP": "“{}” என்பதைத் தட்டிப் பாருங்கள்.", "GUIDE_LONG_PRESS": "“{}” என்பதை அழுத்திப் பிடியுங்கள்.",
        "GUIDE_TYPE": "“{}” என்பதில் உங்கள் உரையை உள்ளிடுங்கள்.", "GUIDE_SCROLL": "“{}” பகுதியில் உருட்டுங்கள்.",
        "GUIDE_BACK": "முந்தைய திரைக்குச் செல்லுங்கள்.", "GUIDE_HOME": "முகப்புத் திரைக்குச் செல்லுங்கள்.",
        "ASK_CHOICE": "எதைத் தேர்ந்தெடுக்க விரும்புகிறீர்கள்? {}", "ASK_CLARIFY": "திரையில் எந்தத் தேர்வை பயன்படுத்த விரும்புகிறீர்கள்?",
        "CHECK_SUCCESS": "நீங்கள் விரும்பியது நடந்ததா?", "WAIT": "நிதானமாகச் செய்யுங்கள்.",
        "CANNOT_HELP": "அடுத்த படியை இங்கே கண்டறிய முடியவில்லை.", "sensitive": "உங்கள் தனியுரிமைக்காக இங்கே நிறுத்துகிறேன்.",
    },
}


def instruction(proposal, elements, language, detail):
    labels = {e.id: e.label for e in elements}
    texts = MESSAGES[language.split("-")[0]]
    text = texts["sensitive" if detail == "sensitive" else proposal.kind]
    if proposal.target:
        return text.format(labels[proposal.target])
    if proposal.choices:
        return text.format(" / ".join(labels[i] for i in proposal.choices))
    return text
