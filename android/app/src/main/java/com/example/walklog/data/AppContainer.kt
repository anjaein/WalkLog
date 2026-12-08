package com.example.walklog.data

import android.content.Context
import com.example.walklog.BuildConfig
import com.example.walklog.R
import com.example.walklog.data.auth.AccountDataCleaner
import com.example.walklog.data.auth.AuthRepository
import com.example.walklog.data.auth.CredentialManagerGoogleIdTokenProvider
import com.example.walklog.data.auth.FirebaseAuthRepository
import com.example.walklog.data.auth.GoogleIdTokenProvider
import com.example.walklog.data.follow.DefaultFollowRepository
import com.example.walklog.data.follow.FollowRepository
import com.example.walklog.data.like.FirebaseLikeRepository
import com.example.walklog.data.language.AppCompatLanguageRepository
import com.example.walklog.data.language.LanguageRepository
import com.example.walklog.data.like.LikeRepository
import com.example.walklog.data.location.FusedLocationRepository
import com.example.walklog.data.location.LocationRepository
import com.example.walklog.data.log.FirebaseLogRepository
import com.example.walklog.data.log.LogRepository
import com.example.walklog.data.onboarding.OnboardingRepository
import com.example.walklog.data.onboarding.SharedPrefsOnboardingRepository
import com.example.walklog.data.permission.AndroidPermissionRepository
import com.example.walklog.data.permission.PermissionRepository
import com.example.walklog.data.place.AddressSearchRepository
import com.example.walklog.data.place.KakaoAddressSearchRepository
import com.example.walklog.data.photo.CloudinaryPhotoRepository
import com.example.walklog.data.photo.GalleryRepository
import com.example.walklog.data.photo.MediaStoreGalleryRepository
import com.example.walklog.data.photo.PhotoProcessor
import com.example.walklog.data.photo.PhotoRepository
import com.example.walklog.data.photo.StoragePhotoRepository
import com.example.walklog.data.save.FirebaseSaveRepository
import com.example.walklog.data.save.SaveRepository
import com.example.walklog.data.search.SearchHistoryRepository
import com.example.walklog.data.search.SharedPrefsSearchHistoryRepository
import com.example.walklog.data.user.FirebaseUserRepository
import com.example.walklog.data.user.UserRepository
import com.google.firebase.Firebase
import com.example.walklog.data.recording.AndroidWalkRecordingRepository
import com.example.walklog.data.recording.GeocoderPlaceNameLookup
import com.example.walklog.data.recording.PlaceNameLookup
import com.example.walklog.data.recording.WalkRecordingRepository
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import com.google.firebase.storage.storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * 앱 전체가 같이 쓰는 Repository 모음. 앱 시작 때 한 번 만들고, ViewModel은 여기서 꺼내 쓴다.
 * 화면 코드는 어떤 구현(Firebase · Cloudinary · 에뮬레이터)이 붙는지 몰라도 된다.
 */
interface AppContainer {
    val authRepository: AuthRepository
    val googleIdTokenProvider: GoogleIdTokenProvider
    val userRepository: UserRepository
    val logRepository: LogRepository
    val photoRepository: PhotoRepository
    val photoProcessor: PhotoProcessor
    val likeRepository: LikeRepository
    val saveRepository: SaveRepository
    val locationRepository: LocationRepository
    val permissionRepository: PermissionRepository
    val searchHistoryRepository: SearchHistoryRepository
    val onboardingRepository: OnboardingRepository
    val languageRepository: LanguageRepository
    val walkRecordingRepository: WalkRecordingRepository
    val galleryRepository: GalleryRepository
    val addressSearchRepository: AddressSearchRepository
    val placeNameLookup: PlaceNameLookup
    val followRepository: FollowRepository
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    // 다른 Repository 는 로그인 uid 를 람다로만 읽어서, 계정 삭제용으로 여기서 함께 만들어도 서로를 만들다 순환하지 않는다
    override val authRepository: AuthRepository by lazy {
        FirebaseAuthRepository(
            Firebase.auth,
            AccountDataCleaner(Firebase.firestore, logRepository, likeRepository, saveRepository, photoRepository, searchHistoryRepository),
        ) { walkRecordingRepository }
    }
    override val googleIdTokenProvider: GoogleIdTokenProvider by lazy {
        CredentialManagerGoogleIdTokenProvider(appContext.getString(R.string.default_web_client_id))
    }
    override val userRepository: UserRepository by lazy { FirebaseUserRepository(Firebase.firestore) { authRepository.currentUserIdNow() } }
    override val logRepository: LogRepository by lazy {
        FirebaseLogRepository(Firebase.firestore, photoRepository) { authRepository.currentUserIdNow() }
    }
    override val likeRepository: LikeRepository by lazy { FirebaseLikeRepository(Firebase.firestore) { authRepository.currentUserIdNow() } }
    override val saveRepository: SaveRepository by lazy { FirebaseSaveRepository(Firebase.firestore) { authRepository.currentUserIdNow() } }
    override val locationRepository: LocationRepository by lazy { FusedLocationRepository(appContext) }
    override val photoProcessor: PhotoProcessor by lazy { PhotoProcessor(appContext) }
    override val permissionRepository: PermissionRepository by lazy { AndroidPermissionRepository(appContext) }
    override val galleryRepository: GalleryRepository by lazy { MediaStoreGalleryRepository(appContext) }
    override val addressSearchRepository: AddressSearchRepository by lazy { KakaoAddressSearchRepository(BuildConfig.KAKAO_REST_API_KEY) }
    override val searchHistoryRepository: SearchHistoryRepository by lazy { SharedPrefsSearchHistoryRepository(appContext) }
    override val onboardingRepository: OnboardingRepository by lazy { SharedPrefsOnboardingRepository(appContext) }
    override val languageRepository: LanguageRepository by lazy { AppCompatLanguageRepository() }
    override val placeNameLookup: PlaceNameLookup by lazy { GeocoderPlaceNameLookup(appContext) }
    override val walkRecordingRepository: WalkRecordingRepository by lazy {
        AndroidWalkRecordingRepository(appContext, locationRepository, photoProcessor, placeNameLookup, System::currentTimeMillis)
    }

    // 따라 걷기는 화면을 옮겨도 이어져야 해서, 화면이 아니라 앱과 함께 사는 스코프에서 위치를 받는다
    override val followRepository: FollowRepository by lazy {
        DefaultFollowRepository(
            logRepository, userRepository, authRepository, locationRepository,
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        )
    }

    // 진짜 Firebase Storage는 카드 등록이 필요해서, 평소(에뮬레이터)엔 에뮬레이터 Storage, 시연 땐 Cloudinary에 올린다
    override val photoRepository: PhotoRepository by lazy {
        if (BuildConfig.USE_EMULATOR) {
            // 기본값이면 오프라인에서 업로드는 10분, 주소 받기 · 삭제는 2분 동안 재시도하며 결과를 붙잡아서, 30초 안에 실패로 돌려받는다
            val storage = Firebase.storage.apply {
                maxUploadRetryTimeMillis = STORAGE_RETRY_TIME_MS
                maxOperationRetryTimeMillis = STORAGE_RETRY_TIME_MS
            }
            StoragePhotoRepository(photoProcessor, storage)
        } else {
            CloudinaryPhotoRepository(photoProcessor, BuildConfig.CLOUDINARY_CLOUD_NAME, BuildConfig.CLOUDINARY_UPLOAD_PRESET)
        }
    }

    private companion object {
        const val STORAGE_RETRY_TIME_MS = 30_000L
    }
}
