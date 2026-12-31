@file:OptIn(ExperimentalMaterial3Api::class)

package com.bachtiyar.tunertone

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private enum class AuthMode { LOGIN, SIGNUP }

private const val EMAIL_REGEX = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$"

private fun formatDateUtc(millis: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("UTC")
    return fmt.format(Date(millis))
}

private fun parseDateUtc(value: String): Long? {
    return try {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.isLenient = false
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        fmt.parse(value)?.time
    } catch (e: Exception) {
        null
    }
}

@Composable
fun AuthPage(onAuthenticated: (UserProfile) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(AuthMode.LOGIN) }
    var name by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var showRegionPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val selectedCountry = findCountryByName(region)
    val dialCode = selectedCountry?.dial.orEmpty()

    val emailError = stringResource(R.string.auth_email_invalid)
    val requiredError = stringResource(R.string.auth_required)
    val passwordShortError = stringResource(R.string.auth_password_short)
    val passwordMismatchError = stringResource(R.string.auth_password_mismatch)
    val birthDateError = stringResource(R.string.auth_birth_date_invalid)
    val phoneError = stringResource(R.string.auth_phone_invalid)

    fun authErrorText(error: AuthError, serverMessage: String): String = when (error) {
        AuthError.CONFIG -> context.getString(R.string.auth_error_config)
        AuthError.NETWORK -> context.getString(R.string.auth_error_network)
        AuthError.INVALID_CREDENTIALS -> context.getString(R.string.auth_error_invalid_credentials)
        AuthError.EMAIL_NOT_CONFIRMED -> context.getString(R.string.auth_error_email_not_confirmed)
        AuthError.USER_EXISTS -> context.getString(R.string.auth_error_user_exists)
        AuthError.WEAK_PASSWORD -> context.getString(R.string.auth_error_weak_password)
        AuthError.UNKNOWN -> serverMessage.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.auth_error_unknown)
    }

    fun submit() {
        errorMessage = null
        infoMessage = null
        val trimmedEmail = email.trim()
        val emailValid = Regex(EMAIL_REGEX).matches(trimmedEmail)
        val phoneDigits = phone.filter { it.isDigit() }.trimStart('0')
        val phoneValid = mode == AuthMode.LOGIN || phoneDigits.length in 6..14
        val birthMillis = parseDateUtc(birthDate.trim())
        val todayEnd = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        val birthYear = birthMillis?.let { millis ->
            Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.YEAR)
        } ?: 0
        val birthDateValid = mode == AuthMode.LOGIN ||
            (birthMillis != null && birthMillis <= todayEnd && birthYear >= 1900)
        when {
            !emailValid -> { errorMessage = emailError; return }
            password.length < 6 -> { errorMessage = passwordShortError; return }
            mode == AuthMode.SIGNUP && password != confirmPassword -> {
                errorMessage = passwordMismatchError; return
            }
            mode == AuthMode.SIGNUP && name.trim().isEmpty() -> { errorMessage = requiredError; return }
            mode == AuthMode.SIGNUP && region.trim().isEmpty() -> { errorMessage = requiredError; return }
            mode == AuthMode.SIGNUP && !birthDateValid -> { errorMessage = birthDateError; return }
            mode == AuthMode.SIGNUP && !phoneValid -> { errorMessage = phoneError; return }
        }
        loading = true
        scope.launch {
            try {
                if (mode == AuthMode.LOGIN) {
                    val profile = SupabaseAuth.signIn(context, trimmedEmail, password)
                    onAuthenticated(profile)
                } else {
                    val fullPhone = if (dialCode.isNotBlank()) "$dialCode$phoneDigits" else phoneDigits
                    val outcome = SupabaseAuth.signUp(
                        context,
                        SignUpForm(
                            name = name.trim(),
                            region = region.trim(),
                            email = trimmedEmail,
                            birthDate = birthDate.trim(),
                            phone = fullPhone,
                            password = password
                        )
                    )
                    when (outcome) {
                        is SignUpOutcome.SignedIn -> onAuthenticated(outcome.profile)
                        SignUpOutcome.NeedsEmailConfirmation -> {
                            infoMessage = context.getString(R.string.auth_check_email)
                            mode = AuthMode.LOGIN
                            password = ""
                            confirmPassword = ""
                        }
                    }
                }
            } catch (e: AuthException) {
                errorMessage = authErrorText(e.error, e.serverMessage)
            } catch (e: Exception) {
                errorMessage = context.getString(R.string.auth_error_unknown)
            } finally {
                loading = false
            }
        }
    }

    val cardRadius = LocalThemeRuntimeTokens.current.cardCornerRadius
    val cardShape = RoundedCornerShape(cardRadius)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.nav_profile),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    stringResource(
                        if (mode == AuthMode.LOGIN) R.string.auth_login_title else R.string.auth_signup_title
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == AuthMode.LOGIN,
                        onClick = { mode = AuthMode.LOGIN; errorMessage = null },
                        label = { Text(stringResource(R.string.auth_login_tab)) }
                    )
                    FilterChip(
                        selected = mode == AuthMode.SIGNUP,
                        onClick = { mode = AuthMode.SIGNUP; errorMessage = null },
                        label = { Text(stringResource(R.string.auth_signup_tab)) }
                    )
                }
                if (mode == AuthMode.SIGNUP) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text(stringResource(R.string.auth_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = region,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.auth_region)) },
                            singleLine = true,
                            trailingIcon = {
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = stringResource(R.string.auth_region_pick))
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            Modifier
                                .matchParentSize()
                                .clickable { showRegionPicker = true }
                        )
                    }
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(120) },
                    label = { Text(stringResource(R.string.auth_email)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                if (mode == AuthMode.SIGNUP) {
                    Box(Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = birthDate,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.auth_birth_date)) },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { showDatePicker = true }) {
                                    Icon(Icons.Filled.DateRange, contentDescription = stringResource(R.string.auth_birth_date_pick))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            Modifier
                                .matchParentSize()
                                .clickable { showDatePicker = true }
                        )
                    }
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { input ->
                            phone = input.filter { it.isDigit() }.take(14)
                        },
                        label = { Text(stringResource(R.string.auth_phone)) },
                        prefix = {
                            if (dialCode.isNotBlank()) {
                                Text(dialCode, fontWeight = FontWeight.SemiBold)
                            }
                        },
                        supportingText = {
                            Text(stringResource(R.string.auth_phone_hint))
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it.take(72) },
                    label = { Text(stringResource(R.string.auth_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                if (mode == AuthMode.SIGNUP) {
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it.take(72) },
                        label = { Text(stringResource(R.string.auth_confirm_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (infoMessage != null) {
                    Text(
                        infoMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (errorMessage != null) {
                    Text(
                        errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Button(
                    onClick = { submit() },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            stringResource(
                                if (mode == AuthMode.LOGIN) R.string.auth_login_button else R.string.auth_signup_button
                            )
                        )
                    }
                }
            }
        }
    }

    if (showRegionPicker) {
        var query by remember { mutableStateOf("") }
        val results = searchCountries(query)
        AlertDialog(
            onDismissRequest = { showRegionPicker = false },
            title = { Text(stringResource(R.string.auth_region_pick_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it.take(40) },
                        label = { Text(stringResource(R.string.auth_region_search)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (results.isEmpty()) {
                        Text(
                            stringResource(R.string.auth_region_not_found),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                            items(results, key = { it.iso }) { country ->
                                Text(
                                    "${country.name} (${country.dial})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            region = country.name
                                            showRegionPicker = false
                                        }
                                        .padding(vertical = 10.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRegionPicker = false }) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }

    if (showDatePicker) {
        val todayEnd = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = parseDateUtc(birthDate) ?: (todayEnd - 18L * 365L * 24L * 60L * 60L * 1000L),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayEnd
                override fun isSelectableYear(year: Int): Boolean = year in 1900..currentYear
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { birthDate = formatDateUtc(it) }
                        showDatePicker = false
                    },
                    enabled = dateState.selectedDateMillis != null
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = dateState, showModeToggle = false)
        }
    }
}
