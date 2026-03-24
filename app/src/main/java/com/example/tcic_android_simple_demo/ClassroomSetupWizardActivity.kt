package com.example.tcic_android_simple_demo

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.qcloudclass.tcic.TCICBasicConfig
import com.qcloudclass.tcic.TCICConfig
import com.qcloudclass.tcic.TCICFooterComponentConfig
import com.qcloudclass.tcic.TCICHeaderComponentConfig
import com.qcloudclass.tcic.TCICMainViewComponentConfig
import com.qcloudclass.tcic.TCICManager
import com.qcloudclass.tcic.TCICMembersComponentConfig
import com.qcloudclass.tcic.TCICMessageComponentConfig
import com.qcloudclass.tcic.TCICLayoutConfig
import com.qcloudclass.tcic.NativeViewCreator
import com.google.android.material.bottomsheet.BottomSheetDialog
import android.graphics.drawable.GradientDrawable
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.WindowManager
import com.qcloudclass.tcic.ComponentConfig
import com.qcloudclass.tcic.LandscapeLayoutConfig
import com.qcloudclass.tcic.PortraitLayoutConfig
import kotlinx.coroutines.*

class ClassroomSetupWizardActivity : AppCompatActivity() {
    companion object {
        private const val TOTAL_STEPS = 3
        private const val DOCUMENTATION_URL =
            "https://cloud.tencent.com/document/product/1639/79895#9b6257f6-95c7-4f5d-9eee-76edd86f80f7"
        private const val PREFS_NAME = "tcic_config_prefs"
        private const val KEY_SECRET_ID = "secret_id"
        private const val KEY_SECRET_KEY = "secret_key"
        private const val KEY_APP_ID = "app_id"
    }

    // UI Components
    private lateinit var step1Circle: View
    private lateinit var step2Circle: View
    private lateinit var step3Circle: View
    private lateinit var step1Text: TextView
    private lateinit var step2Text: TextView
    private lateinit var step3Text: TextView
    private lateinit var connector1: View
    private lateinit var connector2: View
    private lateinit var contentContainer: FrameLayout
    private lateinit var resetButton: ImageButton

    // Step 1 views
    private lateinit var secretKeyEditText: EditText
    private lateinit var secretIdEditText: EditText
    private lateinit var appIdEditText: EditText
    private lateinit var createUserButton: Button
    private lateinit var progressBar: ProgressBar

    // Step 3 views
    private lateinit var classroomList: RecyclerView
    private lateinit var refreshButton: Button

    // Adapter for classroom list
    private lateinit var classroomAdapter: ClassroomAdapter

    // State
    private var currentStepIndex = 0
    private var isProcessing = false
    private var classroomInfo: ClassroomInfo? = null
    private val stepStatus = WizardStepStatus()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_classroom_setup_wizard)

        initializeViews()
        updateStepIndicator()
        initTCICSDK()
        showStep(0)
    }

    private fun initTCICSDK() {
        TCICManager.initialize(this)
        
        // 设置UI事件回调，监听按钮点击（如横竖屏切换按钮）
        TCICManager.setUIEventCallback { eventName, widgetId, data ->
            Log.d("TCIC", "Received UI Event: $eventName, widgetId: $widgetId")
            when (eventName) {
                "switchLayoutOrientation" -> {
                    TCICManager.switchLayoutOrientation()
                }
                "openMorePanel" -> {
                    runOnUiThread { showMorePanel() }
                }
                "openSharePanel" -> {
                    runOnUiThread { showShareBottomSheet() }
                }
                "openFeedbackDialog" -> {
                    runOnUiThread { showFeedbackDialog() }
                }

            }
        }
        
        TCICManager.setCallback(object : TCICManager.TCICCallback {
            override fun onClassEnded() {
                // 课堂结束（使用内置弹窗时触发，当 onClassEndDialogRequested 已设置时此处不会触发）
            }

            override fun onClassEndDialogRequested(closeClass: Runnable) {
                // 课堂结束，SDK 不弹内置弹窗，由业务方自定义处理
                // 使用 TCICManager.getTCICActivity() 获取课堂页面 Context，确保弹窗显示在课堂内
                val tcicActivity = TCICManager.getTCICActivity() ?: return
                runOnUiThread {
                    val dialog = android.app.Dialog(tcicActivity)
                    dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
                    dialog.setCancelable(false)

                    val layout = LinearLayout(tcicActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        setBackgroundColor(Color.parseColor("#2B2F3A"))
                        setPadding(48, 36, 48, 48)
                    }

                    val title = TextView(tcicActivity).apply {
                        text = "课堂已结束"
                        setTextColor(Color.WHITE)
                        textSize = 18f
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                        setPadding(0, 0, 0, 24)
                    }
                    layout.addView(title)

                    val content = TextView(tcicActivity).apply {
                        text = "感谢您的参与！请为本次课堂体验打分。"
                        setTextColor(Color.parseColor("#A0A4B0"))
                        textSize = 14f
                        setPadding(0, 16, 0, 48)
                    }
                    layout.addView(content)

                    val btnLayout = LinearLayout(tcicActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.END
                    }

                    val skipBtn = Button(tcicActivity).apply {
                        text = "跳过"
                        setTextColor(Color.WHITE)
                        setBackgroundColor(Color.parseColor("#3A3E4A"))
                        setOnClickListener {
                            dialog.dismiss()
                            closeClass.run()
                        }
                    }
                    btnLayout.addView(skipBtn, LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = 16 })

                    val submitBtn = Button(tcicActivity).apply {
                        text = "提交评价"
                        setTextColor(Color.WHITE)
                        setBackgroundColor(Color.parseColor("#0B4DFF"))
                        setOnClickListener {
                            dialog.dismiss()
                            closeClass.run()
                        }
                    }
                    btnLayout.addView(submitBtn)

                    layout.addView(btnLayout)

                    dialog.setContentView(layout)
                    dialog.window?.apply {
                        setLayout(
                            (tcicActivity.resources.displayMetrics.widthPixels * 0.8).toInt(),
                            WindowManager.LayoutParams.WRAP_CONTENT
                        )
                        setGravity(Gravity.CENTER)
                        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                    }
                    dialog.show()
                }
            }

            override fun onClassStarted() {
                // 课堂开始，更新mainViewComponentConfig（清除课前等待界面）
                TCICManager.updateMainViewComponentConfig(null)
            }
            override fun onJoinedClassSuccess() {
//                runOnUiThread {
                    Toast.makeText(this@ClassroomSetupWizardActivity, "加入课堂成功", Toast.LENGTH_SHORT).show()
//                }
            }

            override fun afterExitedClass() {
                runOnUiThread {
                    Toast.makeText(this@ClassroomSetupWizardActivity, "已退出课堂，关闭页面", Toast.LENGTH_SHORT).show()
//                    TCICManager.closeTCICActivity()
                }
            }

            override fun onJoinedClassFailed() {
                runOnUiThread {
                    Toast.makeText(this@ClassroomSetupWizardActivity, "加入课堂失败", Toast.LENGTH_SHORT).show()
//                    TCICManager.closeTCICActivity()
                }
            }

            override fun onKickedOffClass() {
                runOnUiThread {
                    Toast.makeText(this@ClassroomSetupWizardActivity, "被踢出课堂", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onMemberJoinedClass(data: Map<*, *>) {
                runOnUiThread {
                    Toast.makeText(
                        this@ClassroomSetupWizardActivity,
                        "成员加入: $data",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            override fun onMemberLeaveClass(data: Map<*, *>) {
                runOnUiThread {
                    Toast.makeText(
                        this@ClassroomSetupWizardActivity,
                        "成员离开: $data",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            override fun onRecivedMessage(message: Map<*, *>) {
//                runOnUiThread {
//                    Toast.makeText(
//                        this@ClassroomSetupWizardActivity,
//                        "收到消息: $message",
//                        Toast.LENGTH_SHORT
//                    ).show()
//                }
            }

            override fun onError(errorCode: String, errorMsg: String) {
                runOnUiThread {
                    Toast.makeText(
                        this@ClassroomSetupWizardActivity,
                        "错误: $errorMsg",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })
    }

    private fun initializeViews() {
        // Step indicators
        step1Circle = findViewById(R.id.step1_circle)
        step2Circle = findViewById(R.id.step2_circle)
        step3Circle = findViewById(R.id.step3_circle)
        step1Text = findViewById(R.id.step1_text)
        step2Text = findViewById(R.id.step2_text)
        step3Text = findViewById(R.id.step3_text)
        connector1 = findViewById(R.id.connector1)
        connector2 = findViewById(R.id.connector2)
        contentContainer = findViewById(R.id.content_container)
        resetButton = findViewById(R.id.reset_button)

        resetButton.setOnClickListener {
            if (!isProcessing && currentStepIndex > 0) {
                showResetConfirmDialog()
            }
        }
        resetButton.visibility = View.GONE
    }

    private fun updateStepIndicator() {
        // Update step 1
        updateStepAppearance(
            step1Circle,
            step1Text,
            0,
            stepStatus.isConfigurationCompleted
        )

        // Update step 2
        updateStepAppearance(
            step2Circle,
            step2Text,
            1,
            stepStatus.isClassroomCreated
        )

        // Update step 3
        updateStepAppearance(
            step3Circle,
            step3Text,
            2,
            stepStatus.isSetupCompleted
        )

        // Update connectors
        connector1.setBackgroundColor(
            if (currentStepIndex > 0 || stepStatus.isConfigurationCompleted)
                ContextCompat.getColor(this, R.color.green)
            else
                ContextCompat.getColor(this, R.color.gray_light)
        )

        connector2.setBackgroundColor(
            if (currentStepIndex > 1 || stepStatus.isClassroomCreated)
                ContextCompat.getColor(this, R.color.green)
            else
                ContextCompat.getColor(this, R.color.gray_light)
        )

        // Update reset button visibility
        resetButton.visibility = if (currentStepIndex > 0 && !isProcessing) View.VISIBLE else View.GONE
    }

    private fun updateStepAppearance(circle: View, text: TextView, stepIndex: Int, isCompleted: Boolean) {
        val isCurrentStep = currentStepIndex == stepIndex
        val isPassed = currentStepIndex > stepIndex || isCompleted

        circle.background = ContextCompat.getDrawable(
            this,
            when {
                isPassed -> R.drawable.circle_green
                isCurrentStep -> R.drawable.circle_blue
                else -> R.drawable.circle_gray
            }
        )

        text.setTextColor(
            ContextCompat.getColor(
                this,
                if (isPassed || isCurrentStep) R.color.black else R.color.gray_dark
            )
        )

        text.typeface = if (isPassed || isCurrentStep)
            android.graphics.Typeface.DEFAULT_BOLD
        else
            android.graphics.Typeface.DEFAULT
    }

    private fun showStep(stepIndex: Int) {
        contentContainer.removeAllViews()

        when (stepIndex) {
            0 -> showConfigurationStep()
            1 -> showClassroomCreationStep()
            2 -> showEnterClassroomStep()
        }
    }

    private fun showConfigurationStep() {
        val view = layoutInflater.inflate(R.layout.step_configuration, contentContainer, false)
        contentContainer.addView(view)

        secretKeyEditText = view.findViewById(R.id.secret_key_edit_text)
        secretIdEditText = view.findViewById(R.id.secret_id_edit_text)
        appIdEditText = view.findViewById(R.id.app_id_edit_text)
        createUserButton = view.findViewById(R.id.create_user_button)
        progressBar = view.findViewById(R.id.progress_bar)

        // 从缓存恢复配置
        loadCachedConfig()

        val documentationLink = view.findViewById<TextView>(R.id.documentation_link)
        documentationLink.setOnClickListener {
            openDocumentation()
        }

        createUserButton.setOnClickListener {
            handleConfiguration()
        }
    }

    private fun loadCachedConfig() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        secretIdEditText.setText(prefs.getString(KEY_SECRET_ID, ""))
        secretKeyEditText.setText(prefs.getString(KEY_SECRET_KEY, ""))
        val appId = prefs.getInt(KEY_APP_ID, 0)
        if (appId > 0) {
            appIdEditText.setText(appId.toString())
        }
    }

    private fun saveConfigToCache(secretId: String, secretKey: String, appId: Int) {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putString(KEY_SECRET_ID, secretId)
            putString(KEY_SECRET_KEY, secretKey)
            putInt(KEY_APP_ID, appId)
            apply()
        }
    }

    private fun showClassroomCreationStep() {
        val view = layoutInflater.inflate(R.layout.step_classroom_creation, contentContainer, false)
        contentContainer.addView(view)

        val createClassroomButton = view.findViewById<Button>(R.id.create_classroom_button)
        val resetButton = view.findViewById<Button>(R.id.reset_button_step2)
        progressBar = view.findViewById(R.id.progress_bar)

        createClassroomButton.setOnClickListener {
            handleClassroomCreation()
        }

        resetButton.setOnClickListener {
            showResetConfirmDialog()
        }
    }

    private fun showEnterClassroomStep() {
        val view = layoutInflater.inflate(R.layout.step_enter_classroom, contentContainer, false)
        contentContainer.addView(view)

        classroomList = view.findViewById(R.id.classroom_list)
        refreshButton = view.findViewById(R.id.refresh_button_step3)

        // Initialize RecyclerView
        classroomList.layoutManager = LinearLayoutManager(this)
        classroomAdapter = ClassroomAdapter()
        classroomList.adapter = classroomAdapter

        // Load classroom list
        loadClassroomList()

        // Set refresh button click listener
        refreshButton.setOnClickListener {
            loadClassroomList()
        }

        // Set enter classroom button click listener
        view.findViewById<Button>(R.id.enter_classroom_button).setOnClickListener {
            handleEnterClassroom()
        }
    }

    private fun loadClassroomList() {
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    TCICCloudApi.getClassroomList()
                }

                if (response.hasError()) {
                    showErrorMessage("获取课堂列表失败: ${response.errorMessage}")
                    return@launch
                }

                classroomAdapter.submitList(response.classrooms)
                classroomAdapter.selectedPosition = -1
                updateEnterButtonState()
                showSuccessMessage("课堂列表已刷新")

            } catch (e: Exception) {
                showErrorMessage("获取课堂列表失败: ${e.message}")
            }
        }
    }

    // Classroom Adapter
    private inner class ClassroomAdapter : RecyclerView.Adapter<ClassroomAdapter.ClassroomViewHolder>() {
        private var classrooms: List<Classroom> = emptyList()
        var selectedPosition = -1

        fun submitList(classrooms: List<Classroom>) {
            this.classrooms = classrooms
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ClassroomViewHolder {
            val view = layoutInflater.inflate(R.layout.item_classroom, parent, false)
            return ClassroomViewHolder(view)
        }

        override fun onBindViewHolder(holder: ClassroomViewHolder, position: Int) {
            val classroom = classrooms[position]
            holder.bind(classroom, position == selectedPosition)
        }

        override fun getItemCount(): Int = classrooms.size

        inner class ClassroomViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val nameText: TextView = itemView.findViewById(R.id.classroom_name)
            private val idText: TextView = itemView.findViewById(R.id.classroom_id)

            fun bind(classroom: Classroom, isSelected: Boolean) {
                nameText.text = classroom.name
                idText.text = "课堂ID: ${classroom.id}"
                itemView.isSelected = isSelected
                itemView.setBackgroundResource(if (isSelected) R.drawable.item_classroom_selector else 0)

                itemView.setOnClickListener {
                    selectedPosition = adapterPosition
                    notifyDataSetChanged()
                    updateEnterButtonState()
                }
            }
        }

        fun getSelectedClassroom(): Classroom? {
            return if (selectedPosition != -1) classrooms[selectedPosition] else null
        }
    }

    private fun updateEnterButtonState() {
        val enterButton = findViewById<Button>(R.id.enter_classroom_button)
        enterButton.isEnabled = classroomAdapter.getSelectedClassroom() != null
    }

    // Data class for classroom
    data class Classroom(
        val id: Int,
        val name: String
    )

    private fun handleConfiguration() {
        if (!validateConfigurationInputs()) return

        setProcessing(true)

        val secretId = secretIdEditText.text.toString()
        val secretKey = secretKeyEditText.text.toString()
        val appId = appIdEditText.text.toString().toInt()

        CoroutineScope(Dispatchers.Main).launch {
            try {
                TCICCloudApi.setConfig(
                    secretId = secretId,
                    secretKey = secretKey,
                    appId = appId
                )

                val response = withContext(Dispatchers.IO) {
                    TCICCloudApi.registerUser()
                }

                if (response.hasError()) {
                    Log.e("error", response.errorMessage);
                    showErrorMessage("注册失败，${response.errorMessage}")
                    return@launch
                }

                // 注册成功后保存配置到缓存
                saveConfigToCache(secretId, secretKey, appId)

                stepStatus.isConfigurationCompleted = true
                currentStepIndex = 1

                classroomInfo = ClassroomInfo(
                    userId = response.userId,
                    token = response.token,
                    roomId = 0
                )

                updateStepIndicator()
                showStep(1)
                showSuccessMessage("用户注册成功!")

            } catch (e: Exception) {
                showErrorMessage("注册失败: ${e.message}")
            } finally {
                setProcessing(false)
            }
        }
    }

    private fun handleClassroomCreation() {
        val info = classroomInfo ?: return

        setProcessing(true)

        CoroutineScope(Dispatchers.Main).launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    TCICCloudApi.createRoom(teacherId = info.userId)
                }

                if (response.hasError()) {
                    showErrorMessage("创建课堂失败，${response.errorMessage}")
                    return@launch
                }

                stepStatus.isClassroomCreated = true
                currentStepIndex = 2

                classroomInfo = info.copy(roomId = response.roomId)

                updateStepIndicator()
                showStep(2)
                showSuccessMessage("课堂创建成功！")

            } catch (e: Exception) {
                showErrorMessage("创建课堂失败: ${e.message}")
            } finally {
                setProcessing(false)
            }
        }
    }

    private fun handleEnterClassroom() {
        val selectedClassroom = classroomAdapter.getSelectedClassroom()
        if (selectedClassroom == null) {
            showErrorMessage("请选择一个课堂")
            return
        }

        val info = classroomInfo ?: return
        
        // 配置头部组件 - 与iOS保持一致
        val headerComponentConfig = TCICHeaderComponentConfig()
        headerComponentConfig.isShowClassInfo = false
        headerComponentConfig.isShowNetworkStatus = false
        headerComponentConfig.isShowClassLogo = false
        headerComponentConfig.isShowQuitButton = false
        headerComponentConfig.isShowLeftQuitButton = true
        headerComponentConfig.portraitHeaderLayout = 0
        // Header 尾部追加三个点更多按钮
        headerComponentConfig.headerActionsTailBuilderJson = """
        {
          "widget": "Touchable",
          "id": "header_more_button",
          "onClick": "openMorePanel",
          "child": {
            "widget": "Box",
            "width": 32,
            "height": 32,
            "alignment": "center",
            "background": "#00000000",
            "child": {
              "widget": "Icon",
              "icon": "more_vert",
              "size": 20,
              "color": "#CFD4E5"
            }
          }
        }
        """.trimIndent()

        // 消息输入区上方追加三个点更多按钮
        val messageComponentConfig = TCICMessageComponentConfig()
        messageComponentConfig.inputExtraActionsBuilderJson = """
        {
          "widget": "Touchable",
          "id": "message_more_button",
          "onClick": "openMorePanel",
          "child": {
            "widget": "Box",
            "width": 20,
            "height": 20,
            "alignment": "center",
            "background": "#00000000",
            "child": {
              "widget": "Icon",
              "icon": "more_vert",
              "size": 20,
              "color": "#CFD4E5"
            }
          }
        }
        """.trimIndent()

        val config = TCICConfig(
            info.token,
            selectedClassroom.id.toString(),
            info.userId,
        )
        config.headerComponentConfig = headerComponentConfig
        config.messageComponentConfig = messageComponentConfig

        // 设置basicConfig - 与iOS保持一致
        val basicConfig = TCICBasicConfig(
            false,  // autoStartClass
            true,   // allowEarlyEnter
            true    // allowPipMode
        )
        basicConfig.setTeacherVideoFloating(false);
        config.basicConfig = basicConfig

        // 设置mainViewComponentConfig - 自定义课前等待界面
        val mainViewBuilderJson = """
        {
  "widget": "SizedBox",
  "expand": true,
  "child": {
    "widget": "Stack",
    "children": [
      {
        "widget": "Positioned",
        "fill": true,
        "child": {
          "widget": "Box",
          "background": {
            "gradient": {
              "begin": "topLeft",
              "end": "bottomRight",
              "colors": ["#0B4DFF", "#6A5CFF", "#0BC6FF"]
            }
          }
        }
      },
      {
        "widget": "Positioned",
        "fill": true,
        "child": {
          "widget": "Opacity",
          "opacity": 0.22,
          "child": {
            "widget": "Image",
            "src": "https://tcic-prod-1257307760.qcloudclass.com/doc/gqc7lpugu87e0sruvl2d_tiw/thumbnail/1.jpg",
            "fit": "cover"
          }
        }
      },
      {
        "widget": "Positioned",
        "fill": true,
        "child": {
          "widget": "Box",
          "background": "rgba(0,0,0,0.30)"
        }
      },
      {
        "widget": "Positioned",
        "fill": true,
        "child": {
          "widget": "SafeArea",
          "child": {
            "widget": "Center",
            "child": {
              "widget": "Padding",
              "padding": { "horizontal": 24 },
              "child": {
                "widget": "Column",
                "mainAxisSize": "min",
                "align": "center",
                "crossAlign": "center",
                "gap": 18,
                "children": [
                  {
                    "widget": "Text",
                    "text": "课堂名称",
                    "textAlign": "center",
                    "maxLines": 2,
                    "overflow": "ellipsis",
                    "fontSize": 26,
                    "fontWeight": "w800",
                    "color": "#FFFFFF"
                  },
                  {
                    "widget": "Text",
                    "text": "老师：老师名称",
                    "textAlign": "center",
                    "maxLines": 1,
                    "overflow": "ellipsis",
                    "fontSize": 16,
                    "fontWeight": "w600",
                    "color": "rgba(255,255,255,0.92)"
                  },
                  {
                    "widget": "Text",
                    "text": "上课时间：2026-02-11 10:00",
                    "textAlign": "center",
                    "maxLines": 1,
                    "overflow": "ellipsis",
                    "fontSize": 14,
                    "fontWeight": "w600",
                    "color": "rgba(255,255,255,0.85)"
                  }
                ]
              }
            }
          }
        }
      }
    ]
  }
}
        """.trimIndent()
        val mainViewComponentConfig = TCICMainViewComponentConfig()
        mainViewComponentConfig.setMainViewBuilder { MainViewNativeViewCreator() }
        // mainViewComponentConfig.builderJson = mainViewBuilderJson
        config.mainViewComponentConfig = mainViewComponentConfig

        val memberListComponentConfig = TCICMembersComponentConfig();
        memberListComponentConfig.teacherRoleBackgroundColor = "#ff0000";
        config.membersComponentConfig = memberListComponentConfig;

        // 注册评价按钮的 NativeViewCreator
        TCICManager.registerNativeViewCreator("rating_button_view") { context, id, args ->
            TextView(context).apply {
                text = "评"
                setTextColor(Color.WHITE)
                textSize = 18f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                elevation = 8f
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#0B4DFF"))
                }
                setOnClickListener { showRatingDialog() }
            }
        }

        // 配置可拖拽评价按钮（右下角浮层）
        val layoutConfig = TCICLayoutConfig()

        val portraitConfig = PortraitLayoutConfig()
        val customComponent = ComponentConfig()
        customComponent.floating = true;
        customComponent.draggable = true;
        customComponent.dragSnapToEdge = true
        customComponent.width = 52.0
        customComponent.height = 52.0
        customComponent.right = 16.0
        customComponent.bottom = 80.0
        customComponent.viewType = "rating_button_view"
        portraitConfig.componentConfig = mapOf("custom2" to customComponent)
        layoutConfig.portraitLayoutConfig = portraitConfig

        val landscapeConfig = LandscapeLayoutConfig()
        val customComponentLandscape = ComponentConfig()
        customComponentLandscape.floating = true
        customComponentLandscape.draggable = true
        customComponentLandscape.dragSnapToEdge = true
        customComponentLandscape.width = 52.0
        customComponentLandscape.height = 52.0
        customComponentLandscape.right = 16.0
        customComponentLandscape.bottom = 80.0
        customComponentLandscape.viewType = "rating_button_view"
        landscapeConfig.componentConfig = mapOf("custom2" to customComponentLandscape)
        layoutConfig.landscapeLayoutConfig = landscapeConfig

        config.layoutConfig = layoutConfig

        TCICManager.setConfig(config)
        val intent = TCICManager.getTCICIntent(this)
        startActivity(intent)
    }

    private fun validateConfigurationInputs(): Boolean {
        if (secretKeyEditText.text.isEmpty() ||
            secretIdEditText.text.isEmpty() ||
            appIdEditText.text.isEmpty()) {
            showErrorMessage("请填写完整的配置信息")
            return false
        }
        return true
    }

    private fun setProcessing(processing: Boolean) {
        isProcessing = processing
        progressBar.visibility = if (processing) View.VISIBLE else View.GONE

        when (currentStepIndex) {
            0 -> createUserButton.isEnabled = !processing
            1 -> {
                val createButton = findViewById<Button>(R.id.create_classroom_button)
                createButton?.isEnabled = !processing
            }
        }

        updateStepIndicator()
    }

    private fun showResetConfirmDialog() {
        AlertDialog.Builder(this)
            .setTitle("确认重置")
            .setMessage("这将清除所有配置信息并返回到第一步，确定要继续吗？")
            .setPositiveButton("确定") { _, _ ->
                resetWizard()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun resetWizard() {
        currentStepIndex = 0
        stepStatus.reset()
        isProcessing = false
        classroomInfo = null

        updateStepIndicator()
        showStep(0)

        showSuccessMessage("已重置到第一步")
    }

    private fun openDocumentation() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DOCUMENTATION_URL))
        startActivity(intent)
    }

    private fun showErrorMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun showSuccessMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    // 从右侧弹出更多面板
    private fun showMorePanel() {
        val tcicActivity = TCICManager.getTCICActivity() ?: return
        val dialog = android.app.Dialog(tcicActivity)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        
        val layout = LinearLayout(tcicActivity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#2B2F3A"))
            setPadding(0, 48, 0, 48)
        }

        // 标题
        val title = TextView(tcicActivity).apply {
            text = "更多"
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(48, 0, 48, 32)
        }
        layout.addView(title)

        // 分割线
        val divider = View(tcicActivity).apply {
            setBackgroundColor(Color.parseColor("#3D4152"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1
            )
        }
        layout.addView(divider)

        // 按钮项
        val items = listOf(
            Triple("收藏", android.R.drawable.btn_star_big_on, "favorite"),
            Triple("分享", android.R.drawable.ic_menu_share, "share"),
            Triple("反馈", android.R.drawable.ic_menu_edit, "feedback")
        )

        for ((label, iconRes, action) in items) {
            val row = LinearLayout(tcicActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(48, 32, 48, 32)
                isClickable = true
                isFocusable = true
                setBackgroundResource(android.R.drawable.list_selector_background)
            }

            val icon = ImageView(tcicActivity).apply {
                setImageResource(iconRes)
                setColorFilter(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(56, 56).apply {
                    marginEnd = 32
                }
            }
            row.addView(icon)

            val text = TextView(tcicActivity).apply {
                this.text = label
                setTextColor(Color.WHITE)
                textSize = 16f
            }
            row.addView(text)

            row.setOnClickListener {
                dialog.dismiss()
                when (action) {
                    "favorite" -> {
                        Toast.makeText(tcicActivity, "已收藏", Toast.LENGTH_SHORT).show()
                    }
                    "share" -> showShareBottomSheet()
                    "feedback" -> showFeedbackDialog()
                }
            }

            layout.addView(row)
        }

        dialog.setContentView(layout)
        dialog.window?.apply {
            setLayout(
                (tcicActivity.resources.displayMetrics.widthPixels * 0.65).toInt(),
                WindowManager.LayoutParams.MATCH_PARENT
            )
            setGravity(Gravity.END)
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setWindowAnimations(android.R.style.Animation_Dialog)
        }
        dialog.show()
    }

    // 底部弹窗 - 分享
    private fun showShareBottomSheet() {
        val tcicActivity = TCICManager.getTCICActivity() ?: return
        val dialog = BottomSheetDialog(tcicActivity)

        val layout = LinearLayout(tcicActivity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#2B2F3A"))
            setPadding(48, 36, 48, 48)
        }

        val title = TextView(tcicActivity).apply {
            text = "分享"
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, 24)
        }
        layout.addView(title)

        val content = TextView(tcicActivity).apply {
            text = "分享功能即将上线，敬请期待..."
            setTextColor(Color.parseColor("#A0A4B0"))
            textSize = 14f
            setPadding(0, 16, 0, 48)
        }
        layout.addView(content)

        val closeBtn = Button(tcicActivity).apply {
            text = "关闭"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#0B4DFF"))
            setOnClickListener { dialog.dismiss() }
        }
        layout.addView(closeBtn)

        dialog.setContentView(layout)
        dialog.show()
    }

    // 中间弹窗 - 反馈
    private fun showFeedbackDialog() {
        val tcicActivity = TCICManager.getTCICActivity() ?: return
        val dialog = android.app.Dialog(tcicActivity)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)

        val layout = LinearLayout(tcicActivity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#2B2F3A"))
            setPadding(48, 36, 48, 48)
        }

        val title = TextView(tcicActivity).apply {
            text = "反馈"
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, 24)
        }
        layout.addView(title)

        val content = TextView(tcicActivity).apply {
            text = "反馈功能即将上线，敬请期待..."
            setTextColor(Color.parseColor("#A0A4B0"))
            textSize = 14f
            setPadding(0, 16, 0, 48)
        }
        layout.addView(content)

        val closeBtn = Button(tcicActivity).apply {
            text = "关闭"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#0B4DFF"))
            setOnClickListener { dialog.dismiss() }
        }
        layout.addView(closeBtn)

        dialog.setContentView(layout)
        dialog.window?.apply {
            setLayout(
                (tcicActivity.resources.displayMetrics.widthPixels * 0.8).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT
            )
            setGravity(Gravity.CENTER)
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
        dialog.show()
    }

    // 中间弹窗 - 评价
    private fun showRatingDialog() {
        val tcicActivity = TCICManager.getTCICActivity() ?: return
        val dialog = android.app.Dialog(tcicActivity)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)

        val layout = LinearLayout(tcicActivity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#2B2F3A"))
            setPadding(48, 36, 48, 48)
        }

        val title = TextView(tcicActivity).apply {
            text = "课堂评价"
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, 24)
        }
        layout.addView(title)

        val content = TextView(tcicActivity).apply {
            text = "评价功能即将上线，敬请期待..."
            setTextColor(Color.parseColor("#A0A4B0"))
            textSize = 14f
            setPadding(0, 16, 0, 48)
        }
        layout.addView(content)

        val closeBtn = Button(tcicActivity).apply {
            text = "关闭"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#0B4DFF"))
            setOnClickListener { dialog.dismiss() }
        }
        layout.addView(closeBtn)

        dialog.setContentView(layout)
        dialog.window?.apply {
            setLayout(
                (tcicActivity.resources.displayMetrics.widthPixels * 0.8).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT
            )
            setGravity(Gravity.CENTER)
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
        dialog.show()
    }
}

// Data classes
data class ClassroomInfo(
    val userId: String,
    val token: String,
    val roomId: Int
)

class WizardStepStatus {
    var isConfigurationCompleted = false
    var isClassroomCreated = false
    var isSetupCompleted = false

    fun reset() {
        isConfigurationCompleted = false
        isClassroomCreated = false
        isSetupCompleted = false
    }
}