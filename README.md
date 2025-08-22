# Google Health Kit Implementation

A modern Android application that integrates with Google Fit to display today's health statistics including steps, calories burned, and distance walked. Built using Jetpack Compose and following MVVM architecture pattern.

## Features

- **Steps Tracking**: Display the number of steps taken today
- **Calories Monitoring**: Show calories burned throughout the day
- **Distance Measurement**: Track total distance walked in kilometers
- **Beautiful UI**: Modern Material Design 3 interface with gradients and cards
- **Permission Handling**: Seamless Google Fit permission management
- **MVVM Architecture**: Clean separation of concerns for maintainable code

## Technical Stack

- **Language**: Kotlin
- **UI Framework**: Jetpack Compose
- **Architecture**: MVVM (Model-View-ViewModel)
- **Google Fit Integration**: Google Play Services Fitness API
- **Dependency Injection**: ViewModelFactory pattern
- **Async Operations**: Kotlin Coroutines
- **State Management**: StateFlow

## Project Structure

```
app/src/main/java/com/app/googlehealthkitimplementation/
├── data/
│   ├── model/
│   │   └── HealthData.kt          # Data models and states
│   └── repository/
│       └── GoogleFitRepository.kt  # Google Fit API interactions
├── presentation/
│   ├── screen/
│   │   └── HomeScreen.kt          # Main UI screen
│   └── viewmodel/
│       ├── HomeViewModel.kt       # ViewModel logic
│       └── HomeViewModelFactory.kt # ViewModel factory
├── ui/theme/                      # Material Design theme
└── MainActivity.kt                # Entry point
```

## Setup Instructions

### Prerequisites

1. **Google Cloud Console Setup**:
   - Create a new project in [Google Cloud Console](https://console.cloud.google.com/)
   - Enable the Fitness API
   - Create OAuth 2.0 credentials for Android
   - Note down your OAuth client ID

2. **Android Studio**:
   - Android Studio Arctic Fox or later
   - Android SDK 24 or higher

### Installation

1. **Clone the repository**:
   ```bash
   git clone <repository-url>
   cd GoogleHealthKitImplementation
   ```

2. **Configure Google Services**:
   - Download `google-services.json` from your Google Cloud Console
   - Place it in the `app/` directory

3. **Update OAuth Configuration**:
   - Add your OAuth client ID to the Google Sign-In configuration
   - Update the fitness options if needed in `GoogleFitRepository.kt`

4. **Build and Run**:
   ```bash
   ./gradlew assembleDebug
   ```

### Google Fit Permissions

The app requests the following permissions:
- `ACTIVITY_RECOGNITION`: For step counting
- `ACCESS_FINE_LOCATION`: For distance tracking
- `BODY_SENSORS`: For calories estimation
- Google Fit data types: Steps, Calories, Distance

## Usage

1. **Launch the App**: Open the application on your device
2. **Grant Permissions**: When prompted, sign in with your Google account and grant fitness data permissions
3. **View Stats**: The home screen will display today's statistics in beautiful cards:
   - 🏃 Steps taken
   - 🔥 Calories burned
   - 🗺️ Distance walked

## Architecture Details

### MVVM Pattern
- **Model**: `HealthData` represents the fitness data structure
- **View**: `HomeScreen` composable renders the UI
- **ViewModel**: `HomeViewModel` manages state and business logic

### State Management
- Uses `StateFlow` for reactive UI updates
- Handles loading, success, error, and permission states
- Automatic data refresh when permissions are granted

### Error Handling
- Graceful error states with retry functionality
- Permission request flow with user-friendly messages
- Network and API error handling

## Contributing

1. Fork the repository
2. Create your feature branch (`git checkout -b feature/AmazingFeature`)
3. Commit your changes (`git commit -m 'Add some AmazingFeature'`)
4. Push to the branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request

## License

This project is licensed under the MIT License - see the LICENSE file for details.

## Support

For support and questions, please open an issue in the repository.
# GooglefitImplementation
