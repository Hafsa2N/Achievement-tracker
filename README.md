# 🎓 Achievement Tracker

A desktop app for engineering students to keep every certificate, internship, hackathon, workshop, paper, and award in one place. You can add achievements by hand or **import certificates and documents**: the app reads them, works out what each one is, and files it automatically.

Built with **Java 17 + Swing** and the [FlatLaf](https://www.formdev.com/flatlaf/) look and feel. No database or server to set up.

![Dashboard](docs/screenshots/dashboard-light.png)

---

## 📸 Screenshots

| All achievements | Dark mode |
|---|---|
| ![All achievements list](docs/screenshots/list-light.png) | ![Dashboard in dark mode](docs/screenshots/dashboard-dark.png) |

**Smart import:** each certificate's details are detected automatically, and you can review them before saving.

<img src="docs/screenshots/import-review.png" alt="Review imported document" width="520">

<sub>The screenshots use sample entries. The app starts empty.</sub>

---

## ✨ Features

| | |
|---|---|
| **Smart import** | Import PDF, DOCX, TXT, or image files, or a whole folder. The app detects the **category**, **title**, **issuer** (Coursera, NPTEL, AWS, Google, Infosys, IEEE, Smart India Hackathon, …), and **date**. |
| **Auto-organised files** | Each document is copied to `AchievementTracker/files/<Year>/<Category>/<Title>.pdf`. If you change an entry's category or date, its file moves to match. |
| **Inbox folder** | Put certificates in `AchievementTracker/Inbox` and they are imported automatically the next time the app starts. |
| **Manual entry** | Title, category, issuer, date, semester (1–8), tags, description, and an attached document. |
| **Dashboard** | Stat cards, charts by category and by year, and your recent achievements. |
| **Browse** | Sidebar categories, a year filter, live search, and drag and drop. |
| **Export** | CSV export, handy when you update your resume. |
| **Light / dark mode** | Your choice is remembered. |
| **Duplicate detection** | The same file is never imported twice. |

**Categories:** Certification/Course · Internship · Competition/Hackathon · Workshop/Seminar · Publication/Paper · Project · Award/Scholarship · Leadership/Volunteering · Sports/Cultural · Other

---

## 📥 Download & run

Go to the [**Releases**](../../releases) page and download one of these:

| File | For | How to run |
|---|---|---|
| `AchievementTracker-windows.zip` | Windows, **no Java needed** | Unzip it, then double-click `AchievementTracker.exe` |
| `AchievementTracker.jar` | Windows / macOS / Linux with **Java 17+** | Double-click it, or run `java -jar AchievementTracker.jar` |

The app starts empty. Add your first achievement or drag in your certificates.

### Where your data is stored
All data stays on your computer, in `<your home folder>/AchievementTracker/`:

```
AchievementTracker/
├── achievements.tsv     ← your list (plain text, easy to back up)
├── files/<Year>/<Category>/…   ← organised copies of your documents
└── Inbox/               ← drop new certificates here
```

To use a different location (for example a cloud-synced folder), pass it as an argument:
`java -jar AchievementTracker.jar "D:\OneDrive\Achievements"`

---

## 🛠️ Build from source

Requires **JDK 17 or newer**.

```bash
# Windows (PowerShell)
.\build.ps1

# macOS / Linux
sh build.sh

# then
java -jar AchievementTracker.jar
```

The build script compiles `src/` and bundles `lib/flatlaf-3.5.4.jar` into a single runnable `AchievementTracker.jar`.

### Project structure
```
src/tracker/
├── Main.java               entry point
├── MainWindow.java         main window: sidebar, dashboard, list, import
├── AchievementDialog.java  add / edit form
├── Theme.java              colours, light/dark mode, custom widgets
├── Achievement.java        data model
├── Category.java           categories
├── AchievementStore.java   saving, loading, and file organisation
├── AutoClassifier.java     detects category / title / issuer / date
└── TextExtractor.java      reads text from PDF / DOCX / TXT
```

### Publishing a release
The GitHub Actions workflow in `.github/workflows/build.yml` builds the app on every push. To publish downloadable files, push a version tag:

```bash
git tag v1.0.0
git push origin v1.0.0
```

This creates a GitHub Release with the `.jar` and the portable Windows `.zip`.

---

## ℹ️ How auto-detection works & its limits

Text is read from PDFs, DOCX, and TXT files, then matched against keyword rules. For example, *"hackathon"* or *"runner-up"* means Competition, and *"NPTEL"* or *"successfully completed the course"* means Certification. The latest date printed on the document is used as the date.

- **Scanned PDFs and photos (JPG/PNG)** contain no readable text, so the app classifies them from the **file name**. A descriptive name like `NPTEL_Data_Structures_2024.pdf` works well.
- During import, choose **"Review each"** to check and correct the detected details before they're saved.
