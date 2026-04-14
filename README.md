# 📱 PotWisE — Spend Wisely

## 🧾 Overview

PotWisE is a personal finance Android application that helps users track expenses, manage savings (Pot system), and analyze spending patterns with **built-in AI/ML capabilities** for anomaly detection and spending forecasting.

The app is built using:

* **Kotlin**
* **MVVM Architecture**
* **Firebase Firestore (Database)**
* **Firebase Authentication (Google Sign-In)**
* **TensorFlow Lite (On-device ML)**
* **Material UI Components**

---

# 🤖 AI/ML Features

## 🔮 Spending Forecast

* On-device TFLite model predicts daily spending
* Learns from transaction history over time
* Projects monthly expenses based on current spending pace
* **Per-user AI brain** - isolated weights stored locally per user

### Technical Details:
- Base model: `base_forecast_model.tflite` (loaded from assets)
- User weights: `forecast_weights_{userId}.bin` (persistent memory)
- Training triggers when new transaction data is available
- Supports cloud sync for AI state backup

## 🚨 Anomaly Detection

**Ensemble approach** combining statistical and neural network methods:

| Stage | Data Requirement | Detection Method |
|-------|------------------|------------------|
| 0 | < 8 unique days | Median Rule (3x median threshold) |
| 1 | 8+ unique days | K-Means (40%) + Autoencoder (60%) |

### Components:
- **KMeansDetector**: Statistical clustering for outlier detection
- **AutoencoderDetector**: Neural network for pattern anomalies
- **Category Ensembles**: Separate "universes" for FOOD, SHOPPING, OTHERS

### Workflow:
1. Detect anomalies in real-time
2. Display warning on Dashboard
3. User can **Acknowledge** (teaches AI this is normal) or **Delete** (removes bad data)
4. Anomalies auto-ignored after acknowledgment

## 🧠 Cloud Sync

AI learning state backs up to Firestore:
```
users/{uid}/ai_state/current
├── forecast_weights: List<Double>
├── multiverse_weights: Map<String, List<Double>>  // per-category anomaly weights
└── last_sync: Long
```

On login, AI state hydrates from cloud → local weights.

---

# 🏗️ Architecture

## 🔷 Pattern: MVVM (Model - View - ViewModel)

### 1. Model
* `Transaction.kt` - Core data model
* Firestore integration

### 2. View (UI Layer)
* Activities + XML layouts
* Handles user interaction only

### 3. ViewModel
* `TransactionViewModel.kt` - Business logic, ML orchestration, Firestore queries

---

# 📂 Project Structure

```
com.potwise.app
│
├── data
│   └── model
│       └── Transaction.kt
│
├── ml
│   ├── TFLiteManager.kt         # 🔮 Forecast model management
│   ├── AnomalyEnsembleManager.kt # 🚨 Ensemble anomaly detector
│   ├── KMeansDetector.kt         # 📊 Statistical outlier detection
│   └── AutoencoderDetector.kt    # 🧠 Neural network anomaly detection
│
├── ui
│   ├── auth
│   │   └── LoginActivity.kt
│   │
│   ├── dashboard
│   │   └── DashboardActivity.kt
│   │
│   ├── transactions
│   │   ├── TransactionsActivity.kt
│   │   ├── TransactionAdapter.kt
│   │   └── FilterData.kt
│   │
│   └── add_transaction
│       └── AddTransactionActivity.kt
│
├── viewmodel
│   └── TransactionViewModel.kt  # 🤖 ML + Data orchestration
│
└── MainActivity.kt
```

---

# 🔐 Authentication Flow

## 🔹 Technology:
* Firebase Authentication (Google Sign-In)

## 🔹 Flow:
1. App opens → `LoginActivity`
2. User clicks **Sign in with Google**
3. Firebase authenticates user
4. If successful:
   * User UID obtained
   * AI state hydrated from cloud (if exists)
   * Navigate to Dashboard
5. Session persists automatically
6. Logout only via drawer

---

# 🗂️ Firestore Database Structure

```
users (collection)
 └── {uid} (document)
      ├── ai_state (subcollection)
      │    └── current (document)
      │         ├── forecast_weights: List<Double>
      │         ├── multiverse_weights: Map<String, List<Double>>
      │         └── last_sync: Long
      │
      └── transactions (subcollection)
           └── {transactionId}
                ├── amount: Double
                ├── type: String
                ├── category: String?
                ├── transfer: Boolean
                ├── description: String
                ├── timestamp: Long
                └── acknowledged: Boolean
```

---

# 📊 Transaction Model

```kotlin
data class Transaction(
    val amount: Double = 0.0,
    val type: String = "",           // INCOME / EXPENSE / MOVE_TO_POT / MOVE_FROM_POT
    val category: String? = null,    // FOOD / SHOPPING / OTHERS
    val transfer: Boolean = false,  // True if pot transfer
    val description: String = "",
    val timestamp: Long = 0L,
    val acknowledged: Boolean = false, // True if user accepted this anomaly
    var documentId: String? = null   // Firestore doc ID (excluded from writes)
)
```

---

# 🧭 Screens & Features

---

## 🔐 1. Login Screen

### Features:
* Google Sign-In
* Loading state
* Auto-login if user already authenticated
* AI state hydration on successful login

---

## 📊 2. Dashboard Screen

### Displays:
* Total Balance
* Income (current month)
* Expense (current month)
* Pot Savings

### Features:
* Category-wise breakdown:
  * FOOD
  * SHOPPING
  * OTHERS
* Recent transactions (top 5)
* AI Insights card:
  * Tomorrow's spending forecast
  * Monthly projection
  * Projected savings
  * Anomaly warnings
* Anomaly management (acknowledge/delete)

### Navigation:
* Click cards → opens filtered transactions

---

## 🤖 AI Insights Card

Displays intelligent analysis:
- **Forecast**: Tomorrow's predicted spending
- **Monthly Projection**: Estimated total expenses
- **Savings Projection**: Expected end-of-month savings
- **Anomaly Warnings**: Unusual spending alerts by category (if any)

### User Actions on Anomalies:
- **Accept**: Mark as legitimate (trains AI to accept similar patterns)
- **Delete**: Remove transaction (cleans bad data)

---

## 📋 3. Transactions Screen

### Features:
* RecyclerView list
* Sorted by latest first
* Filter system
* Anomaly indicators (visual flag)

### 🔥 Filters Supported:

| Filter   | Type                     |
|----------|--------------------------|
| Transfer | Boolean                  |
| Type     | INCOME / EXPENSE / POT   |
| Category | FOOD / SHOPPING / OTHERS |
| Month    | JAN–DEC                  |
| Year     | 1960–Current             |

### 🔧 Filter Logic:
* Firestore handles:
  * type
  * category (conditional)
* Local filtering:
  * transfer
  * month/year

---

## ➕ 4. Add Transaction Screen

### Features:
* Add:
  * Income
  * Expense
  * Transfer to/from pot
* Category selection (for expenses)
* Description field
* Stores timestamp
* Saves to Firestore under user
* **Auto-trains AI** on new data

---

## ⚙️ 5. Navigation Drawer

### Items:
* Dashboard
* Transactions
* Add Transaction
* Settings (future)
* Logout
* **Factory Reset** (danger zone)

---

## 🗑️ Factory Reset

**DANGER ZONE** feature that:
1. Deletes all transactions from Firestore
2. Deletes AI state document
3. Deletes user document
4. Wipes local AI brain files
5. Logs user out

---

# 🔄 Data Flow

### Adding Transaction:
```
UI → ViewModel → Firestore → Train AI → Sync to Cloud
```

### Fetching:
```
Firestore → ViewModel → UI
```

### AI Hydration (on login):
```
Cloud → ViewModel → TFLiteManager / AnomalyEnsembleManager
```

---

# 🔥 Filtering Flow

```
User selects filters → FilterData object →
ViewModel builds query →
Firestore fetch →
Local filtering →
UI update
```

---

# 🧠 Important Logic Rules

### 1. Category visibility:
* Only for:
  * type = EXPENSE
  * transfer = false

### 2. Pot Calculation:
```
pot = TO_POT - FROM_POT
balance = income - expense - TO_POT + FROM_POT
```

### 3. Sorting:
```
sortedByDescending(timestamp)
```

### 4. AI Training Rules:
* Only train if new data available (timestamp check)
* Block training if loss is Infinity/NaN
* Backup to cloud after every training

### 5. Anomaly Detection Stages:
```
Stage 0 (< 8 days): Median Rule
Stage 1 (8+ days): K-Means + Autoencoder Ensemble
```

---

# ⚡ Performance Optimizations

* Firestore queries minimized
* Sorting handled locally
* Filters partially offloaded to backend
* On-device ML (no network latency)
* AI state cached locally
* Cloud sync only on significant changes

---

# 🎨 UI/UX Features

* Floating Action Button
* Drawer Navigation
* Loading states
* Empty states
* Active filter display
* Smooth transitions
* Anomaly warning indicators
* AI insights card
* Danger zone confirmations

---

# 🔐 Security

* Data scoped per user:
```
users/{uid}/transactions
users/{uid}/ai_state
```
* No cross-user access
* AI weights isolated per user

---

# 🚀 Future Enhancements

* Settings screen
* Dark mode
* Charts (Pie / Line)
* Export data
* Budget alerts
* More ML models
* Recurring transactions
* Budget limits per category
* Spending goals

---



# 🎯 Key Strengths

* Clean architecture (MVVM)
* Scalable backend structure
* Real-time capable
* Multi-user support
* **On-device AI** (no cloud ML costs)
* **Per-user AI isolation**
* **Self-learning system**
* Modular codebase
* Anomaly awareness

---

# 🧠 How to Extend (for AI / Dev)

To modify:

* **UI** → Activities/XML
* **Logic** → ViewModel
* **Data** → Firestore schema
* **ML Models** → TensorFlow Lite files
* **Anomaly Detection** → AnomalyEnsembleManager, KMeansDetector, AutoencoderDetector

---

# 📌 Conclusion

PotWisE is a **complete personal finance management app** with:

* Real-world architecture
* Production-level features
* Clean and scalable design
* **Built-in AI/ML for spending intelligence**
* **On-device learning with cloud backup**
* **Automated anomaly detection**
