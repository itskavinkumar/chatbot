# 🤖 Bob — Java Terminal AI Chatbot

Bob is a lightweight, zero-dependency AI chatbot built in pure Java. It runs directly in your terminal and supports conversational AI with memory, live local system time awareness, and AI image generation — without requiring external Maven/Gradle libraries.

---

## ✨ Features

* **Conversational AI with Memory:** Powered by Groq (`openai/gpt-oss-120b`), Bob remembers your conversation history within a session so you can ask follow-up questions naturally.
* **AI Image Generation (`draw <prompt>`):** Type `draw` followed by any description to generate an image via Pollinations.ai, save it locally as a `.png` file, and automatically open it in your default image viewer.
* **Live Local Time & Date Awareness:** Injects your PC's live `ZonedDateTime` into every prompt so Bob always knows the exact current local date, time, and timezone.
* **Clean UTF-8 Terminal Output:** Automatically configures Windows consoles (`chcp 65001`) and normalizes special characters so emojis, quotes, and punctuation display cleanly without garbled symbols.
* **Zero External Dependencies:** Uses only Java's built-in standard libraries (`java.net.http.HttpClient`, `java.nio.file`, `java.time`, `java.awt.Desktop`).
* **Secure API Key Management:** Loads your API key from a local `.env` file or system environment variable, keeping secrets out of Git history.

---

## 🛠️ Prerequisites

* **Java Development Kit (JDK) 11 or higher** (JDK 17+ recommended)
* A free **Groq API Key** from [console.groq.com](https://console.groq.com)

---

## 📁 Project Structure

```text
chatmine/
├── src/
│   └── main/
│       └── java/
│           └── Main.java       # Core chatbot application
├── .env                        # Local secret API key (ignored by Git)
├── .env.example                # Template showing required environment variables
├── .gitignore                  # Excludes .env, .class, and generated .png files
└── README.md                   # Project documentation
```

---

## 🚀 Setup & Installation

### 1. Clone the Repository
```bash
git clone [https://github.com/itskavinkumar/chatbot.git](https://github.com/itskavinkumar/chatbot.git)
cd chatbot
```

### 2. Configure Your API Key
Create a `.env` file in the root project folder and add your Groq API key:
```env
GROQ_API_KEY=gsk_your_actual_groq_api_key_here
```

### 3. Compile & Run
Open a terminal in the root project folder and run:

**Windows (PowerShell / CMD):**
```powershell
javac -encoding UTF-8 src\main\java\Main.java
java -cp src\main\java Main
```

**macOS / Linux:**
```bash
javac -encoding UTF-8 src/main/java/Main.java
java -cp src/main/java Main
```

---

## 💬 Usage & Commands

Once Bob starts, interact using these commands:

| Command / Input | Action | Example |
| :--- | :--- | :--- |
| **Any normal text** | Chat with Bob using Groq LLM | `Explain recursion simply` |
| **`draw <prompt>`** | Generates a `.png` image and opens it | `draw a cyberpunk cat in neon rain` |
| **`bye`** | Exits the chatbot cleanly | `bye` |

---

## ⚙️ How It Works Under the Hood

1. **Startup & Environment Loading:** On launch, `loadApiKey()` checks your OS environment variables first and falls back to reading `GROQ_API_KEY` from the local `.env` file. On Windows, it switches the terminal code page to UTF-8 (`chcp 65001`).
2. **Input Routing:** The main `while` loop reads user input via `Scanner`:
   * Typing `bye` breaks the loop and closes the app.
   * Starting a message with `draw ` extracts the prompt, URL-encodes it, and calls `generateImage()`.
   * Any other text is appended to the in-memory `history` list.
3. **Text Chat Pipeline:** Before sending a request to `https://api.groq.com/openai/v1/chat/completions`, Java formats the PC's current `ZonedDateTime` into a `system` message, combines it with the conversation `history`, and sends an HTTP `POST` request using `HttpClient`. Regex parsing (`extractContent`) extracts and cleans the model's reply.
4. **Image Generation Pipeline:** `generateImage()` sends an HTTP `GET` request to `https://image.pollinations.ai/prompt/<encoded_prompt>?nologo=true`, streams the response bytes directly into a timestamped file (`bob_img_<timestamp>.png`) using `Files.copy()`, and launches it with `Desktop.getDesktop().open()`.