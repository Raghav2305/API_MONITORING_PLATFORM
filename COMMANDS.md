# Quick Reference — Commands & Flows

---

## Local Development (without Docker)

```bash
# Start PostgreSQL and Redis (must be running locally)
# Then start the backend
mvn spring-boot:run

# Start the frontend
cd streamlit-frontend
streamlit run app.py
```

- Backend: http://localhost:8080
- Swagger: http://localhost:8080/swagger-ui.html
- Frontend: http://localhost:8501

---

## Docker Compose (full stack locally)

```bash
# Start everything (first time builds the image — takes a few minutes)
docker compose up --build -d

# Check containers are running
docker compose ps

# View logs
docker compose logs -f app

# Stop everything
docker compose down
```

- Backend: http://localhost:8080
- Swagger: http://localhost:8080/swagger-ui.html

---

## Kubernetes via Minikube

### First time setup (already done — skip if cluster exists)

```bash
minikube start
kubectl apply -f k8s/namespace.yml
kubectl apply -f k8s/secrets.yml
kubectl apply -f k8s/postgres.yml
kubectl apply -f k8s/redis.yml
kubectl apply -f k8s/app.yml
```

### Every time you want to use the app

```bash
# 1. Start Minikube
minikube start

# 2. Check pods are running (wait until all show 1/1 Running)
kubectl get pods -n api-monitor

# 3. Get the app URL
minikube service api-monitor-app -n api-monitor --url

# Open <URL>/swagger-ui.html in your browser
```

### If pods are missing after minikube start

```bash
helm upgrade api-monitor helm/api-monitor -n api-monitor
kubectl get pods -n api-monitor
```

### Stop Minikube when done

```bash
minikube stop
```

---

## Helm (manage the Kubernetes deployment)

```bash
# Install fresh
helm install api-monitor helm/api-monitor -n api-monitor

# Apply changes after editing helm/api-monitor/values.yaml or templates
helm upgrade api-monitor helm/api-monitor -n api-monitor

# Check release status
helm list -n api-monitor

# Uninstall
helm uninstall api-monitor -n api-monitor
```

---

## Tests

```bash
# Run all tests (requires PostgreSQL and Redis running)
mvn test
```

---

## Default Credentials

| Username | Password | Role  |
|----------|----------|-------|
| admin    | admin123 | ADMIN |
| viewer   | viewer123 | VIEWER |
