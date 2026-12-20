# Exam Scheduler

SE 302 term project – a desktop application for the Student Affairs office that builds the
exam schedule of an exam interval from the classroom list and the attendance lists.

Team: Serkan, Pelin, Sude, Zeynep, Duru.
Requirements: [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md) · User Manual: [docs/USER_MANUAL.html](docs/USER_MANUAL.html).

## What it does

1. **Import** the data files (a whole folder at once, single files, or drag and drop). The kind of each file is recognised from its content.
2. **Edit** the data if needed: add / rename / delete courses, classrooms, students, attendance lists.
3. **Choose** the number of days and exam slots per day.
4. **Generate** the schedule. Rules that always hold:
   - no student has two exams at the same time,
   - no student has exams in two consecutive slots,
   - no student has more than 2 exams a day,
   - a classroom hosts one exam per slot and never exceeds its capacity (large courses are split over classrooms).
5. **View** the schedule by day, by course, by classroom and by student; **export** it as CSV.

If the exams do not fit, the program says so, explains why, shows the best partial schedule
and proposes the smallest interval that works – it never breaks a rule.

## Download and install

No Java or other software is needed: every setup file contains its own Java runtime.
The setup also installs the documentation in a **Documentation** folder next to the program:
the User Manual (`User Manual.html`, opens in any web browser), the requirements and this README.

Open the [latest release](https://github.com/SerkanAtakk/exam-scheduler/releases/latest) and download the file for your computer:

| Computer | File |
|---|---|
| Windows 10 / 11 | `Exam-Scheduler-1.0.0-Windows.exe` |
| Mac with an Apple chip (M1, M2, M3, M4) | `Exam-Scheduler-1.0.0-Mac-Apple-Silicon.dmg` |
| Mac with an Intel chip | `Exam-Scheduler-1.0.0-Mac-Intel.dmg` |

To see which chip a Mac has: Apple menu ▸ About This Mac.

**Windows:** double-click the `.exe` and follow the steps. The setup file is not code-signed, so
Windows SmartScreen may show "Windows protected your PC": click **More info ▸ Run anyway**.
Start the program from the Start menu or the desktop shortcut.

**macOS:** open the `.dmg` and drag **Exam Scheduler** into **Applications**. The app is not
signed by Apple, so the first start is blocked with "Exam Scheduler Not Opened": click **Done**,
open **System Settings ▸ Privacy & Security**, scroll down, click **Open Anyway** next to
"Exam Scheduler" and confirm. From then on it opens normally.

## Build from source

### Requirements

- JDK 17 or newer
- Maven 3.8 or newer (downloads JavaFX 21 and JUnit 5 on the first build)

### Run

```bash
mvn javafx:run
```

or build the runnable jar and start it:

```bash
mvn package
```

```bash
java -jar target/exam-scheduler-1.0.0.jar
```

The jar contains the JavaFX libraries of the operating system it was **built on**, so build
it on Windows to get the Windows version.

Try it with `File ▸ Load Sample Data`, or import the `sample-data` folder.

## Tests

```bash
mvn test
```

The unit tests cover the importer, data repository, scheduler (including random data sets), validator,
exporter, settings, help content.

## Setup files

The setup files of a release are built by GitHub: **Actions ▸ Release ▸ Run workflow** builds
the Windows `.exe` and both macOS `.dmg` files with the documentation inside, checks that each one
installs and starts, and publishes them as a GitHub Release together with the source code.

To build the Windows setup file by hand, on a Windows machine with JDK 17+ and the WiX Toolset 3 installed:
run `mvn package`, copy `target/exam-scheduler-1.0.0.jar` into an empty `dist` folder, put the documentation
into a `Documentation` folder (as the workflow does), then:

```bash
jpackage --name "Exam Scheduler" --app-version 1.0.0 --input dist --main-jar exam-scheduler-1.0.0.jar --main-class se302.examscheduler.Launcher --app-content Documentation --type exe --win-menu --win-shortcut --win-dir-chooser
```

Every step, including the macOS `.dmg` files, is in [.github/workflows/main.yml](.github/workflows/main.yml).

## Screenshots

| Data | No solution | Schedule by day |
|---|---|---|
| ![data](docs/screenshots/1_data.png) | ![no solution](docs/screenshots/3_no_solution.png) | ![by day](docs/screenshots/4_schedule_by_day.png) |

## Project structure

```
src/main/java/se302/examscheduler/
  Launcher, MainApp          start-up
  model/                     classrooms, courses, data repository, schedule, settings
  io/                        CSV import, data export, schedule export
  scheduler/                 the scheduling engine (no UI code)
  validation/                independent check of a finished schedule
  ui/                        main window, shared state, dialogs
  ui/data/                   Data tab (create / edit / remove)
  ui/settings/               Settings tab, saved preferences
  ui/schedule/               Schedule tab with the four views
  ui/help/                   user manual window
src/main/resources/          style sheet, user manual text
src/test/java/               unit tests
sample-data/                 the sample files given with the project
docs/                        requirements, user manual (HTML), screenshots
.github/workflows/main.yml   release workflow: builds the Windows and macOS setup files
```

## How the scheduler works

- Courses that share a student are connected in a **conflict graph**; connected courses may not be in the same or in neighbouring slots.
- Courses are placed one by one, **most constrained first** (fewest feasible slots left, then most conflicts) – the greedy idea of DSatur graph colouring.
- The slot tried first depends on the chosen goal: emptiest day first to spread the exams evenly, or earliest day first to finish in as few days as possible.
- For *crowded days first / last* the finished schedule's days are reordered so that the days with the most exam-takers come at the beginning or at the end of the interval.
- When a course has no feasible slot the search **backtracks**; if a node limit is reached it restarts with a random order until the time budget (3 s) is used.
- Classrooms are assigned per slot: the smallest classroom that fits, or several classrooms for a large course.
- Before searching, two lower bounds on the number of days are computed (busiest student; largest group of pairwise conflicting courses). If the interval is shorter, "no solution" is reported immediately with the reason.
