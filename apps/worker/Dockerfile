# 측정 워커 이미지. pnpm workspace를 쓰므로 빌드 컨텍스트는 레포 루트다.
#   docker build -f apps/worker/Dockerfile -t lighttrace-worker .

FROM node:22-bookworm-slim AS build
# lefthook postinstall이 git 훅을 설치하지 않게 한다
ENV CI=true
RUN corepack enable
WORKDIR /repo

# 의존성 설치 레이어를 소스 변경과 분리해 캐시한다
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml tsconfig.base.json ./
COPY packages/schema/package.json packages/schema/
# worker 테스트만 쓰는 devDependency지만, 설치 때 workspace 패키지를 찾을 수 있어야 한다
COPY packages/kwcag/package.json packages/kwcag/
COPY apps/worker/package.json apps/worker/
RUN pnpm install --frozen-lockfile

COPY packages/schema packages/schema
COPY apps/worker apps/worker
RUN pnpm --filter @lighttrace/worker build \
  && pnpm --filter @lighttrace/worker deploy --prod /out

FROM node:22-bookworm-slim
# chromium: Lighthouse가 띄울 브라우저, fonts-noto-cjk: 한글 페이지 렌더링용 글꼴
RUN apt-get update \
  && apt-get install -y --no-install-recommends chromium fonts-noto-cjk \
  && rm -rf /var/lib/apt/lists/*
ENV CHROME_PATH=/usr/bin/chromium \
  NODE_ENV=production
WORKDIR /app
COPY --from=build --chown=node:node /out .
USER node
CMD ["node", "dist/index.js"]
