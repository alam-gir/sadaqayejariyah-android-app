package com.example.sadaqayejariyah.ui.tasbih

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sadaqayejariyah.data.local.entity.ZikrItem
import com.example.sadaqayejariyah.data.repository.ZikrRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CreateZikrViewModel @Inject constructor(
    private val zikrRepository: ZikrRepository,
) : ViewModel() {
    fun create(item: ZikrItem) {
        viewModelScope.launch { zikrRepository.createCustom(item) }
    }

    fun update(item: ZikrItem) {
        viewModelScope.launch { zikrRepository.update(item) }
    }
}
