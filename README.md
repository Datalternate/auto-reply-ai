# AI Auto Reply App

Android app that uses Accessibility Service + Overlay to read messages from **any app** and auto-reply with smart responses.

Works across apps. Completely free.

---

## Easiest way: Get the APK from GitHub (Recommended)

### Step 1 – Create a free GitHub repository
1. Go to https://github.com/new
2. Name it something like `auto-reply-ai`
3. Click **Create repository**

### Step 2 – Upload this project
On your computer:

```bash
# Unzip the project first, then:
cd AutoReplyApp

git init
git add .
git commit -m "Initial AI Auto Reply app"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/auto-reply-ai.git
git push -u origin main
```

(Replace `YOUR_USERNAME` with your GitHub username)

### Step 3 – Download the ready APK
1. Go to your repository on GitHub
2. Click the **Actions** tab
3. Click the latest workflow run (it starts automatically after you push)
4. Wait 2–4 minutes until it finishes (green checkmark)
5. Scroll down to **Artifacts**
6. Download **AutoReply-APK**
7. Unzip it → you will get the `.apk` file
8. Transfer the APK to your phone and install it

You can also click **Run workflow** manually anytime on the Actions page.

---

## Alternative: Build with Android Studio
1. Open the project in Android Studio
2. Click the green Run button or Build → Build APK

---

## After installing on your phone
1. Open **AI Auto Reply**
2. Grant **Display over other apps**
3. Enable the **Accessibility Service** (AI Auto Reply Service)
4. Open any messaging app and test

---

## Notes
- Currently uses simple rule-based replies (works offline)
- Easy to later add free AI (Groq, Gemini, etc.)
- The Accessibility Service can see content from all apps — only enable it while testing

Enjoy!
