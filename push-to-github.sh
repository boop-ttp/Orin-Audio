#!/usr/bin/env bash
set -e

read -rp "GitHub username: " GH_USER
read -rp "Repo name [orin-hires]: " GH_REPO
GH_REPO="${GH_REPO:-orin-hires}"
read -rp "Git email: " GH_EMAIL

git config --global user.name "$GH_USER"
git config --global user.email "$GH_EMAIL"
git config --global credential.helper store

if [ ! -d .git ]; then
  git init
  git branch -M main
fi

git add .
git commit -m "ORIN HI-RES Android app v1.0.0" || echo "Không có thay đổi mới để commit."

REMOTE_URL="https://github.com/${GH_USER}/${GH_REPO}.git"
if git remote get-url origin >/dev/null 2>&1; then
  git remote set-url origin "$REMOTE_URL"
else
  git remote add origin "$REMOTE_URL"
fi

echo "Khi hỏi Password, hãy dán Personal Access Token (quyền: repo + workflow)."
git push -u origin main
