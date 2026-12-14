# Freelance Manager

A desktop app for freelancers to manage clients, projects and billable time.

## Features
- Client and project records with hourly rates in rand
- Start/stop work timer that survives closing the app
- Earnings per session and in total
- PDF invoices for unbilled time
- Earnings dashboard by client and month
- Edit and delete records, with billed history protected
- Automatic daily backups (the last 7 are kept)

## Built with
Java 17, Swing, SQLite (JDBC), Apache PDFBox, Maven

## Run it
Open the folder in Apache NetBeans, then Build and Run. Data is saved to `freelance.db` in your home folder.

## Roadmap
- ✅ Phase 1: Clients and projects
- ✅ Phase 2: Work timer
- ✅ Phase 3: PDF invoices
- ✅ Phase 4: Earnings dashboard, editing and deleting records
- ✅ Phase 5: Backups, tests, Windows installer and first release

## Download
[Get the latest Windows installer](https://github.com/Cals36/FreelanceManager/releases/latest)

## Example invoice

![Example PDF invoice](docs/invoice-example.png)
