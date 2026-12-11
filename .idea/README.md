# RecipeMate AI 🍳

An Android cooking assistant that generates recipes from the ingredients you have, **online and offline**.

Built for the Mobile Application Development (MAD) Lab final project.

## Features
- Sign up, login and logout (Firebase Authentication)
- **AI Chef**
    - Online: Gemini through Firebase AI Logic
    - Offline: on-device Gemma 3 1B model (MediaPipe LLM Inference)
    - The app switches automatically based on internet availability
- Pantry, Grocery List and Meal Planner with full CRUD
- Favorites: save, search and remove recipes
- Profile screen with account info and sign out
- Per-user cloud storage in Cloud Firestore with secure rules

## Tech Stack
Java, XML layouts, Firebase Authentication, Cloud Firestore, Firebase AI Logic, Firebase App Check, MediaPipe tasks-genai.

## Firestore Security Rules
Each user can read and write only their own data:

    match /users/{userId}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }

## Setup
1. Clone the repository and open it in Android Studio.
2. Create a Firebase project, register the app with package `com.recipemate.ai`, and place your own `google-services.json` in the `app/` folder (it is not included in this repository for security).
3. Enable Email/Password authentication, Cloud Firestore and Firebase AI Logic.
4. Run the app on a physical Android device.

## Offline AI model
The model file is not included because of its size (555 MB). Download `gemma3-1b-it-int4.task` from the LiteRT Community on Hugging Face, then copy it to the phone:

    adb push gemma3-1b-it-int4.task /sdcard/Android/data/com.recipemate.ai/files/

## Limitations
Offline generation is slower than online on low-end phones. Signing up a brand-new account requires internet.

## Author
Momina Qureshi, Institue of Space and technology campus KICSIT, Mobile Application Development Lab