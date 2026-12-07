# Sentiment Service — Spring Boot + AI в Minikube

Учебный проект: контейнерное Java-приложение (Spring Boot + Actuator) с встроенной
ML-моделью анализа тональности, развёрнутое в Minikube с 3 репликами, Service типа
`LoadBalancer`, Ingress на `/api`, HPA по CPU и мониторингом Prometheus + Grafana.

**Стек:** Java 25 (Temurin), Gradle 9.8.2 (wrapper), Spring Boot 4.2.0.

## Что внутри

```
.
├── build.gradle                # Spring Boot 4.2.0, Java 25
├── settings.gradle
├── gradlew / gradlew.bat       # Gradle 9.8.2 wrapper
├── gradle/wrapper/             # wrapper jar + properties
├── Dockerfile                  # multi-stage build (Gradle -> JRE 25)
├── src/main/java/com/example/sentiment/
│   ├── SentimentApplication.java
│   ├── api/                    # REST-контроллер + DTO + обработка ошибок
│   └── model/                  # Multinomial Naive Bayes + токенизатор
├── src/main/resources/
│   ├── application.yml         # Actuator/Prometheus
│   └── training-data.csv       # обучающий корпус модели
├── manifests/                  # namespace, deployment, service, ingress, hpa
├── monitoring/                 # ServiceMonitor + Grafana dashboard JSON
├── scripts/loadtest.sh         # генератор нагрузки для HPA
└── REPORT.md                   # аналитический отчёт (3+ статьи arXiv)
```

## API

| Метод | Путь | Описание |
|-------|------|----------|
| POST | `/api/sentiment` | анализ тональности `{"text":"..."}` |
| GET  | `/api/sentiment/model` | информация о модели |
| GET  | `/actuator/health` | health (liveness/readiness) |
| GET  | `/actuator/prometheus` | метрики для Prometheus |

Модель — **Multinomial Naive Bayes** (Multinomial NB, сглаживание Лапласа),
обучается при старте на встроенном корпусе. Это настоящая классическая ML-модель,
работающая офлайн; интерфейс `SentimentModel` позволяет заменить её на
трансформер (DJL/ONNX) без изменения API.

## Инструкция по локальному запуску и настройке
### Шаг 0. Предварительные условия

```bash
minikube status          # кластер должен быть запущен
kubectl get nodes
```

Локальный тулчейн (для Docker-сборки не обязателен — всё собирается внутри образа):

```bash
java -version        # должно быть 25 (Temurin)
gradle --version     # Gradle 9.8.2
```

Убедись, что ты в группе `docker` (иначе `minikube`/`docker build` не работают):

```bash
sudo usermod -aG docker $USER && newgrp docker
```

Включаем нужные addons:

```bash
minikube addons enable ingress
minikube addons enable metrics-server
kubectl get pods -n ingress-nginx
kubectl get pods -n kube-system | grep metrics-server
```

### Шаг 1. Сборка Docker-образа

Собираем образ **внутри Docker-демона minikube**, чтобы кластер видел его без registry:

```bash
eval $(minikube docker-env)
docker build -t sentiment-service:1.0.0 .
docker images | grep sentiment-service
```

Собрать локально тем же wrapper-ом (без Docker) можно так:

```bash
./gradlew clean bootJar      # артефакт: build/libs/app.jar
./gradlew test               # запуск тестов
```

### Шаг 2. Развёртывание (3 реплики, Service, Ingress, HPA)

```bash
kubectl apply -f manifests/namespace.yaml
kubectl apply -f manifests/deployment.yaml
kubectl apply -f manifests/service.yaml
kubectl apply -f manifests/ingress.yaml

kubectl -n sentiment get pods -o wide
kubectl -n sentiment get deploy,svc,ingress
kubectl -n sentiment rollout status deploy/sentiment-service
```

Должно быть **3 пода** в состоянии `Running`.

HPA применяем после того, как поднялся metrics-server (иначе будет `unknown`):

```bash
kubectl apply -f manifests/hpa.yaml
kubectl -n sentiment get hpa
```

### Шаг 3. Доступ к приложению

В Minikube внешний IP для `LoadBalancer` появляется только после туннеля — запусти в **отдельном терминале**:

```bash
minikube tunnel
```

Затем:
```bash
kubectl -n sentiment get svc sentiment-service   # EXTERNAL-IP должен стать 127.0.0.1 / IP
curl -s -X POST http://127.0.0.1/api/sentiment \
  -H 'Content-Type: application/json' \
  -d '{"text":"I absolutely love this fast and reliable service"}' | jq
```

### Шаг 4. HPA: проверка автомасштабирования по CPU

```bash
kubectl -n sentiment get hpa -w
```

В другом терминале создаём нагрузку.
Наблюдаем, как `TARGETS` превышает 60 % и число реплик растёт:

```bash
kubectl -n sentiment get hpa
kubectl -n sentiment get pods
```


## Шаг 5. Мониторинг: Prometheus + Grafana (Helm)

Если Helm не установлен:
```bash
curl -fsSL -o get_helm.sh https://raw.githubusercontent.com/helm/helm/main/scripts/get-helm-3
chmod 700 get_helm.sh
./get_helm.sh
helm version
```

Установка стека:
```bash
helm repo add prometheus-community https://prometheus-community.github.io/helm-charts
helm repo update
kubectl create namespace monitoring
helm install prometheus prometheus-community/kube-prometheus-stack \
  -n monitoring --set grafana.adminPassword=admin
kubectl -n monitoring get pods
```

Подключаем сервис к Prometheus (ServiceMonitor):

```bash
kubectl apply -f monitoring/servicemonitor.yaml
kubectl -n sentiment get servicemonitor
# через ~1 минуту проверь таргет:
kubectl -n monitoring port-forward svc/prometheus-kube-prometheus-prometheus 9090:9090
# открой http://localhost:9090 -> Status -> Targets, найди sentiment-service
```

Grafana:
```bash
kubectl -n monitoring port-forward svc/prometheus-grafana 3000:80
# http://localhost:3000  логин: admin  пароль: admin
```

Импорт дашборда: `Dashboards → New → Import → Upload JSON →
monitoring/grafana-dashboard.json`.


### Шаг 6. Проверка метрик напрямую

```bash
kubectl -n sentiment port-forward svc/sentiment-service 8080:80
curl -s http://localhost:8080/actuator/prometheus | grep -E 'sentiment_predictions_total|jvm_memory'
curl -s http://localhost:8080/actuator/health
```

### Локальный запуск без Kubernetes

Через Gradle (Java 25):
```bash
./gradlew bootRun
```

Или через Docker:
```bash
docker build -t sentiment-service:1.0.0 .
docker run --rm -p 8080:8080 sentiment-service:1.0.0
```

Проверка:
```bash
curl -s -X POST http://localhost:8080/api/sentiment \
  -H 'Content-Type: application/json' \
  -d '{"text":"I love it"}' | jq
```
