#!/usr/bin/env bash
set -e

read -rp "GitHub username [boop-ttp]: " GH_USER
GH_USER="${GH_USER:-boop-ttp}"
read -rp "Repo name [Orin-Audio]: " GH_REPO
GH_REPO="${GH_REPO:-Orin-Audio}"
read -rp "Git email: " GH_EMAIL

git config --global user.name "$GH_USER"
git config --global user.email "$GH_EMAIL"
git config --global credential.helper store

if [ ! -d .git ]; then
  git init
  git branch -M main
fi

git add .
git commit -m "Orin Audio Android app v1.0.0" || echo "Khong co thay doi moi de commit."

REMOTE_URL="https://github.com/${GH_USER}/${GH_REPO}.git"
if git remote get-url origin >/dev/null 2>&1; then
  git remote set-url origin "$REMOTE_URL"
else
  git remote add origin "$REMOTE_URL"
fi

echo "Khi hoi Password, dan Personal Access Token (quyen: repo + workflow)."
git push -u origin main
