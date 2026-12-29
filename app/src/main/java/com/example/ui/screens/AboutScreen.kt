package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.domain.toPersianDigits
import com.example.ui.theme.LocalExtendedTypography
import com.example.ui.theme.RoozDimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ext = LocalExtendedTypography.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("درباره روزواژه") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(RoozDimens.screenMargin),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(RoozDimens.cardGap)
            ) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                    ) {
                        Text(
                            "روزواژه (RoozVazhe)",
                            style = ext.headlineEmphasized,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "برنامه کاملاً آفلاین برای یادگیری واژگان پرکاربرد انگلیسی (سطوح A1 تا B2) ویژه فارسی‌زبانان با تکرار فاصله‌دار، یادآور هوشمند و تلفظ صوتی.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                    ) {
                        Text(
                            "درباره سازنده",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "مهندس محمد ویسی",
                            style = ext.titleEmphasized
                        )
                        Text(
                            "کارشناسی ارشد مهندسی الکترونیک",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "کارشناسی مهندسی نرم‌افزار",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                    ) {
                        Text("حریم خصوصی و عملکرد آفلاین", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "روزواژه هیچ‌گونه حساب کاربری، تبلیغات، ردیابی، سرویس ابری یا دسترسی اینترنت ندارد. تمامی داده‌ها، واژه‌های شخصی، یادداشت‌ها و آمار پیشرفت صرفاً روی دستگاه شما ذخیره می‌شوند و تنها در صورت درخواست خودتان از طریق فایل پشتیبان JSON منتقل می‌گردند.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                    ) {
                        Text("قلم‌ها و مجوزها", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "• فارسی: قلم Vazirmatn (تحت مجوز SIL Open Font License 1.1)\n• انگلیسی: قلم Roboto Flex (تحت مجوز SIL Open Font License 1.1)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    "نسخه برنامه: ${BuildConfig.VERSION_NAME.toPersianDigits()}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = RoozDimens.sm, bottom = RoozDimens.md),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}
