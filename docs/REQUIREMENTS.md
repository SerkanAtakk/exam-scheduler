# Exam Scheduler – Requirements

Extracted from the project description video (SE 302, recorded 22.10.2025, 7 min 47 s).
Times in brackets are approximate positions in the video.

**Customer / only user:** the Student Affairs office (the instructor plays this role).

## 1. Purpose

A desktop application that helps Student Affairs create the schedule of an exam interval
(e.g. the midterm weeks). There is a fixed number of days, classrooms, courses, and
students registered to those courses [0:20–1:00].

## 2. Functional requirements

### Data input
| ID | Requirement | Source | Implemented in |
|---|---|---|---|
| F1 | The user imports files into the application; data does not have to be typed in by hand. | 3:00–3:30 | `CsvImporter`, File ▸ Import |
| F2 | At least two files are needed: classrooms with capacities, and courses with their registered students (attendance lists). Course and student lists are also provided. | 2:20–2:40 | `DataFileType` (mandatory / optional) |
| F3 | The sample data is only an example: any number of classrooms with different capacities, any number of courses with different numbers of students must work. | 1:40–2:20 | tests with random data |
| F4 | The user can change a file and import it again. | 3:30–3:50 | re-import replaces the old data |
| F5 | The data can be created, edited and removed (and re-imported). | 3:40–4:00 | Data tab, `DataRepository` |

### Scheduling
| ID | Requirement | Source | Implemented in |
|---|---|---|---|
| F6 | The program produces an exam schedule: every course gets a day, a slot and classroom(s). | 3:10–3:20 | `ExamScheduler` |
| F7 | **Constraint 1:** no student is assigned exams in two consecutive slots (there is a break in between). | 4:30–4:45 | `SlotSearch.canPlace`, `ScheduleValidator` |
| F8 | **Constraint 2:** a student has at most 2 exams per day. | 4:45–5:00 | same |
| F9 | The number of days and the number of slots per day are inputs (example: 5 days, 4 slots). | 5:40–5:50 | Settings tab, `ScheduleConfig` |
| F10 | If no schedule exists, the program says "there is no solution", or offers a way out such as more slots per day or more days in the interval. Constraints 1 and 2 must not be changed. | 5:30–6:40 | red banner with reason and "Extend to N days" |
| F11 | (Optional) optimisation: balance exams over the interval, finish in the minimum number of days, use a minimum or a balanced number of classrooms, put crowded courses at the beginning or the end. | 6:40–7:30 | `OptimizationGoal`, `RoomPolicy` |

### Output
| ID | Requirement | Source | Implemented in |
|---|---|---|---|
| F12 | For each classroom: the exams that take place in it. | 4:00–4:10 | Schedule ▸ By Classroom |
| F13 | For each student: the student's exam schedule. | 4:10–4:15 | Schedule ▸ By Student |
| F14 | For each course: the exact time and the assigned classroom. | 4:15–4:25 | Schedule ▸ By Course |
| F15 | For each day: the exams in each slot. | 4:25–4:30 | Schedule ▸ By Day |

### Help
| ID | Requirement | Source | Implemented in |
|---|---|---|---|
| F16 | The application has help menus. | 2:50–3:00 | Help menu, `HelpWindow`, `manual.txt` |

## 3. Non-functional requirements

| ID | Requirement | Source | How it is met |
|---|---|---|---|
| N1 | Desktop application for Windows. | 2:40 | Java 17 + JavaFX; runs on Windows, macOS, Linux |
| N2 | Single user, no accounts, no network. | 2:45–2:55 | no login, no server, no database; data comes from files |
| N3 | Usable by office staff. | implied | three numbered tabs, drag and drop, warnings with line numbers, built-in manual |
| N4 | A wrong file never crashes the program. | implied by F1/F4 | tolerant parser, import report |
| N5 | The result is trustworthy. | implied by F7/F8 | independent `ScheduleValidator`, automated tests |

## 4. Rules added by the team (derived, not stated in the video)

- A student cannot sit two exams in the same slot.
- A classroom hosts one exam per slot and never more students than seats.
- A course larger than one classroom is split over several classrooms; the schedule shows where each student sits.
- The last slot of a day and the first slot of the next day are **not** consecutive.

## 5. Assumptions and open questions for the customer

1. **Relaxing constraints.** The video first lists "relaxing the no-consecutive constraint" among the options when there is no solution, then says the two constraints cannot be changed. We implemented the strict reading: the constraints are never broken; the program proposes more days or more slots instead. *Confirm.*
2. **Consecutive across days.** We assume an overnight gap is a break. *Confirm.*
3. **Splitting a course over classrooms.** We assume it is allowed. *Confirm.*
4. **Slot times and dates.** Not mentioned; we added optional start date, exam duration and break length so the schedule shows real dates and times.
5. **Technology.** The video only says "desktop / Windows application". We chose Java + JavaFX. *Confirm that this is acceptable and whether an installer is expected.*
6. **Export.** Not mentioned; we added CSV export of the four views because the office will need to publish the schedule.

## 6. Result with the customer's sample data

250 students, 20 courses of 40 students, 10 classrooms of 40 seats.

Every pair of the 20 courses shares at least one student. Two such courses can neither
share a slot nor sit in consecutive slots, so a day of 4 slots holds at most 2 of them:
**at least 10 days are needed**. With 5 days × 4 slots the program reports that there is
no solution, explains why, and proposes 10 days – with which all 20 exams are scheduled.
