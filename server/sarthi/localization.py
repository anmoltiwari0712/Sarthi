"""Render only validated decisions; labels stay in the original screen language."""
MESSAGES = {
    "en": {
        "GUIDE_TAP": "Try tapping “{}”.", "GUIDE_LONG_PRESS": "Press and hold “{}”.",
        "GUIDE_TYPE": "Enter your text in “{}”.", "GUIDE_SCROLL": "Scroll through “{}”.",
        "GUIDE_BACK": "Go back one screen.", "GUIDE_HOME": "Go to your home screen.",
        "ASK_CHOICE": "Which did you mean? {}", "ASK_CLARIFY": "What would you like to do on this screen?",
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


DETAILS = {
    "return_app": ["Open recent apps and return to the app you were using.", "हाल के ऐप खोलें और पिछले ऐप पर लौटें।", "சமீபத்திய செயலிகளைத் திறந்து முந்தைய செயலிக்குத் திரும்புங்கள்."],
    "wrong_app": ["Another app opened. Go back to the previous app.", "दूसरा ऐप खुला है। पिछले ऐप पर लौटें।", "வேறொரு செயலி திறந்துள்ளது. முந்தைய செயலிக்குத் திரும்புங்கள்."],
    "wrong_page": ["A different screen opened. Go back one screen.", "अलग स्क्रीन खुली है। एक स्क्रीन पीछे जाएँ।", "வேறொரு திரை திறந்துள்ளது. ஒரு திரை பின்னால் செல்லுங்கள்."],
    "dialog": ["A dialog is open. Read it and decide how to continue.", "एक संवाद खुला है। उसे पढ़कर स्वयं विकल्प चुनें।", "ஒரு உரையாடல் திறந்துள்ளது. படித்துவிட்டு உங்கள் விருப்பத்தைத் தேர்ந்தெடுக்கவும்."],
    "unreadable": ["I can’t see a labelled control here. You can go back or stop.", "यहाँ कोई नाम वाला विकल्प नहीं दिख रहा। पीछे जाएँ या रोकें।", "பெயருள்ள கட்டுப்பாடு தெரியவில்லை. பின்னால் செல்லலாம் அல்லது நிறுத்தலாம்."],
    "repeated_failure": ["Let’s try again. What would you like to do from this screen?", "फिर से कोशिश करें। इस स्क्रीन पर आप क्या करना चाहते हैं?", "மீண்டும் முயற்சிக்கலாம். இந்தத் திரையில் என்ன செய்ய விரும்புகிறீர்கள்?"],
}


def instruction(proposal, elements, language, detail):
    if detail in DETAILS:
        return DETAILS[detail][("en-IN", "hi-IN", "ta-IN").index(language)]
    labels = {e.id: e.label for e in elements}
    texts = MESSAGES[language.split("-")[0]]
    text = texts["sensitive" if detail == "sensitive" else proposal.kind]
    if proposal.target:
        return text.format(labels[proposal.target])
    if proposal.choices:
        return text.format(" / ".join(f"{n}. {labels[i]}" for n, i in enumerate(proposal.choices, 1)))
    return text

# The badge numbers remain in the caption. Speech uses the same validated
# targets in the same order, so a person's ordinal reply still selects the badge.
CHOICE_SPEECH = {
    "en-IN": ("Did you mean {}?", ", or ", " or ", "I see {label} more than once. Which numbered highlight do you mean?"),
    "hi-IN": ("आपका मतलब {} है?", ", या ", " या ", "{label} एक से ज़्यादा जगह पर है। आप किस नंबर वाला विकल्प चाहते हैं?"),
    "ta-IN": ("{} எது வேண்டும்?", ", அல்லது ", " அல்லது ", "{label} பல இடங்களில் இருக்கிறது. எந்த எண்ணைக் காட்டும் இடம் வேண்டும்?"),
}


SPOKEN_ACTIONS = {
    "en-IN": {"GUIDE_TAP": "You can tap {}.", "GUIDE_LONG_PRESS": "Keep your finger on {} for a moment."},
    "hi-IN": {"GUIDE_TAP": "आप {} पर टैप कर सकते हैं।", "GUIDE_LONG_PRESS": "{} पर उंगली रखकर थोड़ी देर दबाए रखें।"},
    "ta-IN": {"GUIDE_TAP": "{} என்பதைத் தட்டலாம்.", "GUIDE_LONG_PRESS": "{} என்பதைச் சிறிது நேரம் அழுத்திப் பிடிக்கவும்."},
}


def spoken_instruction(proposal, elements, language, caption):
    by_id = {e.id: e.label for e in elements}
    pattern = SPOKEN_ACTIONS[language].get(proposal.kind)
    if pattern and proposal.target:
        return pattern.format(by_id[proposal.target])
    if proposal.kind != "ASK_CHOICE":
        return caption
    labels = [by_id[i] for i in proposal.choices]
    question, last_of_three, last_of_two, duplicate = CHOICE_SPEECH[language]
    if len(set(label.casefold() for label in labels)) == 1:
        return duplicate.format(label=labels[0])
    # For mixed duplicate labels tell the listener the badge number only where needed.
    number = {"en-IN": "number {}", "hi-IN": "नंबर {}", "ta-IN": "எண் {}"}[language]
    repeated = [label.casefold() for label in labels]
    names = [label if repeated.count(label.casefold()) == 1 else f"{label}, {number.format(i)}"
             for i, label in enumerate(labels, 1)]
    joiner = last_of_two if len(names) == 2 else last_of_three
    return question.format(", ".join(names[:-1]) + joiner + names[-1])
