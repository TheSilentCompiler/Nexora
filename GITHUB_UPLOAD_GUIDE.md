# Nexora — Upload to GitHub from Windows

**Use this clean source folder**, not the original ZIP that contained temporary patch archives and compiled `.class` files. GitHub is helpful for source version control but the instructor still requires a separate source-code ZIP (or files) and a single PDF on eLearning.

1. Install Git for Windows if `git --version` fails. Sign in to GitHub in the browser.
2. On GitHub, click **New repository**, name it `Nexora`, choose Private or Public, and **do not initialize it with a README, .gitignore, or license** (those files are already included). Create the repository.
3. In VS Code PowerShell, opened in the clean Nexora folder, enter:

```powershell
git init
git add .
git status
```

**Before committing:** check the staged file list. It must not include passwords, API keys, `.env`, `.class`, `target`, or demo student data that should remain private. Real secrets should only be configured locally, never committed. If the staged set looks safe, continue:

```powershell
git commit -m "Initial Nexora DSA project source"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/Nexora.git
git push -u origin main
```

Replace `YOUR_USERNAME` with the actual GitHub account name. If Git requests credentials, use GitHub's supported browser/sign-in method; **never paste a password or token into source files**. If the remote is already configured, check with `git remote -v` instead of running `git remote add` again.

4. Check the GitHub repo in a browser: README, backend/front end source, migrations and Maven Wrapper should all appear. Do not assume setup works merely because the upload succeeded; test `SETUP_WINDOWS.md` on a new machine.
5. For eLearning, prepare the required PDF with member names/roll numbers/section, video link, and run instructions; upload a separate ZIP of this clean source. Your demonstration video must be 5–8 minutes and mention all members with roll numbers.
