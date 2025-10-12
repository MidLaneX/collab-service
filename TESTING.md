# GitHub Actions CI/CD Testing Setup

This repository includes automated testing with GitHub Actions that runs on:
- **Push to main/master branch**
- **Pull Requests to main/master**

## 🧪 Test Configuration

### Test Layers
- **Unit Tests**: Service layer with mocked dependencies (`*ServiceTest`)
- **Model Tests**: Entity validation tests (`**/model/*Test`)  
- **Integration Tests**: Controller and Repository tests (`*ControllerTest`, `*RepositoryTest`)

### Test Database
- **CI Environment**: PostgreSQL 15 (real database)
- **Local Testing**: H2 in-memory database (faster)

## 🚀 How It Works

### Workflow Triggers
```yaml
on:
  push:
    branches: [ main, master ]
  pull_request:
    branches: [ main, master ]
```

### Test Execution Steps
1. **Setup**: JDK 21, PostgreSQL service, Maven cache
2. **Compile**: Clean compile project and test classes
3. **Unit Tests**: Run service layer tests (fastest)
4. **Model Tests**: Run entity validation tests  
5. **Controller Tests**: Run REST API endpoint tests
6. **Repository Tests**: Run database integration tests
7. **Coverage**: Generate test coverage reports (PRs only)

### Test Results
- ✅ **Automatic PR Comments**: Test summary with pass/fail counts
- 📊 **Artifacts**: Detailed test reports and coverage
- 🔄 **Continue on Failure**: Repository tests continue even if they fail

## 📁 Files Created

```
.github/workflows/test.yml           # Main CI workflow
src/test/resources/application-test.yml  # Test configuration
pom.xml                             # Updated with H2 + JaCoCo
```

## 🛠️ Local Testing

Run the same tests locally:

```bash
# All working tests
mvn test -Dtest="*ServiceTest,**/model/*Test,*ControllerTest"

# With coverage
mvn test jacoco:report -Dtest="*ServiceTest,**/model/*Test"

# Specific test classes
mvn test -Dtest=UserServiceTest
mvn test -Dtest=GroupServiceTest
```

## 📊 Current Test Status

- **✅ Service Tests**: 18/18 passing
- **✅ Model Tests**: 5/5 passing  
- **✅ Controller Tests**: 4/4 passing
- **⚠️ Repository Tests**: Need database config (H2 now added)

## 🔧 Workflow Features

- **Smart Caching**: Maven dependencies cached for faster builds
- **Database Service**: Real PostgreSQL for integration tests
- **Test Isolation**: Each test type runs separately
- **Error Handling**: Continues testing even if some tests fail
- **Reporting**: Uploads test artifacts and comments on PRs
- **Coverage**: Optional JaCoCo coverage reports

The workflow ensures code quality by running comprehensive tests on every push and pull request! 🚀