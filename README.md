# app

petclinic 애플리케이션 소스. `web`(프론트) · `was`(API) 두 이미지를 만든다.

## 1. 구조

```text
app/
├── .github/
│   ├── CODEOWNERS
│   └── workflows/
│       ├── branch-guard.yml   main PR 은 dev 에서만
│       └── app.build.yml      빌드 검증 · ECR/ACR push · k8s 이미지 태그 갱신
├── web/                       web 소스 + Dockerfile
└── was/                       was 소스 + Dockerfile
```

앱을 추가하면 `{앱}/Dockerfile`, `app.build.yml` 의 `matrix.app`, infra `shared` 의 저장소 목록, k8s `apps/petclinic` 차트(values · 템플릿의 앱 목록)에 같은 이름을 넣는다.

## 2. 파이프라인

```text
feat/<작업> ──push──▶ dev ──PR──▶ main ──병합──▶ 빌드 1번 ─┬─▶ ECR (서울)  <IMAGE_PREFIX>-web:<sha7>
   빌드 검증            빌드 검증   빌드 검증                 └─▶ ACR (한국)  <IMAGE_PREFIX>-web:<sha7>
                                   + 팀장 승인                          │
                                                                        ▼
                                              k8s 저장소 dev 브랜치에 태그 커밋 (bump-k8s)
                                                                        │
                                              k8s dev → main PR 팀장 승인 → Argo CD 배포
```

| 이벤트 | 하는 일 | 자격 증명 |
|---|---|---|
| `feat/**` · `dev` push, PR(→dev, →main) | `docker build` 만 (push 없음) | 없음 |
| main push(병합) · 수동 | 빌드 → ECR · ACR push → k8s dev 에 태그 커밋 | environment `release` |

- 태그는 커밋 SHA 7자리다. ECR · ACR 저장소를 IMMUTABLE 로 두면 같은 태그를 덮어쓸 수 없다.
- 이미지는 한 번 빌드해서 두 레지스트리에 같은 다이제스트로 올린다. Azure(AKS)와 AWS(EKS)가 같은 이미지를 실행한다.
- 배포도 PR 승인을 거친다. 이미지 태그는 k8s 저장소 **dev** 에 커밋되고, k8s 의 dev → main PR 이 병합되어야 Argo CD 가 반영한다.

## 3. GitHub 설정

| 종류 | 이름 | 값 |
|---|---|---|
| Variable | `AWS_REGION` | `ap-northeast-2` (ECR 리전, 서울) |
| Variable | `AZURE_TENANT_ID` · `AZURE_SUBSCRIPTION_ID` | |
| Variable | `ACR_NAME` | ACR 이름(`<ACR_NAME>.azurecr.io`) |
| Variable | `IMAGE_PREFIX` | `petclinic` → 저장소 `petclinic-web` · `petclinic-was` |
| Variable | `K8S_BOT_APP_ID` | k8s 저장소에 쓰기 권한이 있는 GitHub App ID. 비워두면 bump-k8s 를 건너뛴다 |
| Secret | `K8S_BOT_PRIVATE_KEY` | 위 GitHub App 의 private key |
| Environment `release` (배포 브랜치 `main` 만) | `AWS_ROLE_ARN` · `AZURE_CLIENT_ID` | infra global 이 만든 이미지 push 용 역할 · 관리 ID |

Ruleset 은 infra 와 같다. main 의 필수 체크는 `branch guard / dev-only`, `app build / build (web)`, `app build / build (was)` 이다.
