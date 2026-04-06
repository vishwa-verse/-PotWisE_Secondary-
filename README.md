# 📱 PotWisE — Spend Wisely

## 🧾 Overview

PotWisE is a personal finance Android application that helps users track expenses, manage savings (Pot system), and analyze spending patterns.

The app is built using:

* **Kotlin**
* **MVVM Architecture**
* **Firebase Firestore (Database)**
* **Firebase Authentication (Google Sign-In)**
* **Material UI Components**

---

# 🏗️ Architecture

## 🔷 Pattern: MVVM (Model - View - ViewModel)

### 1. Model

* `Transaction.kt`
* Represents a single transaction object stored in Firestore

### 2. View (UI Layer)

* Activities + XML layouts
* Handles user interaction only

### 3. ViewModel

* `TransactionViewModel.kt`
* Handles:

    * Firestore queries
    * Business logic
    * Filtering
    * Data transformation

---

# 📂 Project Structure

```
com.potwise.app
│
├── data
│   └── model
│       └── Transaction.kt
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
│   ├── add_transaction
│   │   └── AddTransactionActivity.kt
│   │
│   └── settings (future)
│
├── viewmodel
│   └── TransactionViewModel.kt
│
└── MainActivity.kt (Auth routing only)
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

    * User UID is obtained
    * Navigate to Dashboard
5. Session persists automatically
6. Logout only via drawer

---

# 🗂️ Firestore Database Structure

```
users (collection)
 └── {uid} (document)
      └── transactions (subcollection)
           └── {transactionId}
                ├── amount: Double
                ├── type: String
                ├── category: String
                ├── transfer: Boolean
                ├── timestamp: Long
```

---

# 📊 Transaction Model

```kotlin
data class Transaction(
    val amount: Double = 0.0,
    val type: String = "",
    val category: String = "",
    val transfer: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
```

---

# 🧭 Screens & Features

---

## 🔐 1. Login Screen

<img width="420" height="879" alt="image" src="https://github.com/user-attachments/assets/2085d24c-e356-4136-ad04-d9428272e0f7" />

### Features:

* Google Sign-In
* Loading state
* Auto-login if user already authenticated

  


---

## 📊 2. Dashboard Screen

<img width="406" height="870" alt="image" src="https://github.com/user-attachments/assets/896f4f92-ea5f-4c1f-912b-027a399becfd" />


### Displays:

* Total Balance
* Income
* Expense
* Pot Savings

### Features:

* Category-wise breakdown:

    * FOOD
    * SHOPPING
    * OTHERS
* Recent transactions (top 5)
* Smart warnings:

    * Low balance
    * Suggest using pot

### Navigation:

* Click cards → opens filtered transactions

---

## 📋 3. Transactions Screen

<img width="414" height="876" alt="image" src="https://github.com/user-attachments/assets/f9d5b35f-ef36-4640-ac96-48654c6e2992" />


### Features:

* RecyclerView list
* Sorted by latest first
* Filter system

---

### 🔥 Filters Supported:

<img width="409" height="872" alt="image" src="https://github.com/user-attachments/assets/87d290b1-2fc0-4c63-821a-36e6e7800a9b" />


| Filter   | Type                     |
| -------- | ------------------------ |
| Transfer | Boolean                  |
| Type     | INCOME / EXPENSE / POT   |
| Category | FOOD / SHOPPING / OTHERS |
| Month    | JAN–DEC                  |
| Year     | 1960–Current             |

---

### 🔧 Filter Logic:

* Firestore handles:

    * type
    * category (conditional)
* Local filtering:

    * transfer
    * month/year

---

## ➕ 4. Add Transaction Screen

<img width="417" height="879" alt="image" src="https://github.com/user-attachments/assets/a64b5b11-4d58-4c90-859b-3d977b21ce54" />


### Features:

* Add:

    * Income
    * Expense
    * Transfer to/from pot
* Stores timestamp
* Saves to Firestore under user

---

## ⚙️ 5. Navigation Drawer

<img width="419" height="870" alt="image" src="https://github.com/user-attachments/assets/21f6a7e4-c3a7-49c7-b28c-ba68a9e53cf6" />


### Items:

* Dashboard
* Transactions
* Add Transaction
* Settings (future)
* Logout

---

# 🔄 Data Flow

### Adding Transaction:

```
UI → ViewModel → Firestore
```

### Fetching:

```
Firestore → ViewModel → UI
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

---

### 2. Pot Calculation:

```
pot = TO_POT - FROM_POT
balance = income - expense - TO_POT + FROM_POT
```

---

### 3. Sorting:

```
sortedByDescending(timestamp)
```

---

# ⚡ Performance Optimizations

* Firestore queries minimized
* Sorting handled locally
* Filters partially offloaded to backend

---

# 🎨 UI/UX Features

* Floating Action Button
* Drawer Navigation
* Loading states
* Empty states
* Active filter display
* Smooth transitions

---

# 🔐 Security

* Data scoped per user:

```
users/{uid}/transactions
```

* No cross-user access

---

# 🚀 Future Enhancements

* Settings screen
* Dark mode
* Charts (Pie / Line)
* Export data
* Budget alerts
* AI insights

---

# 🧪 Testing Scenarios

### Multi-user:

* User A data isolated
* User B separate
* Re-login restores data

### Filters:

* All combinations tested

---

# 🎯 Key Strengths

* Clean architecture (MVVM)
* Scalable backend structure
* Real-time capable
* Multi-user support
* Modular codebase

---

# 🧠 How to Extend (for AI / Dev)

To modify:

* UI → Activities/XML
* Logic → ViewModel
* Data → Firestore schema

---

# 📌 Conclusion

PotWise is a **complete personal finance management app** with:

* Real-world architecture
* Production-level features
* Clean and scalable design


```
```
