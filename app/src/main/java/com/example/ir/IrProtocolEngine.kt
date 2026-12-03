package com.example.ir

import com.example.ir.protocols.Coolix24Protocol
import com.example.ir.protocols.ElectraYkrT111EProtocol
import com.example.ir.protocols.Midea48Protocol
import com.example.model.AcState
import com.example.model.CommandActionType
import com.example.model.ProtocolFrame
import com.example.model.RemoteProfile
import com.example.model.TempUnit

class IrProtocolEngine {

    fun encode(
        profile: RemoteProfile,
        state: AcState,
        actionType: CommandActionType,
        displayUnit: TempUnit = TempUnit.CELSIUS,
        carrierHz: Int = profile.defaultCarrierHz,
    ): ProtocolFrame {
        return when (profile) {
            RemoteProfile.YKR_T_111E ->
                ElectraYkrT111EProtocol.encode(
                    state = state,
                    actionType = actionType,
                    carrierHz = carrierHz,
                )
            RemoteProfile.MIDEA_48 ->
                Midea48Protocol.encode(
                    state = state,
                    actionType = actionType,
                    displayUnit = displayUnit,
                    carrierHz = carrierHz,
                )
            RemoteProfile.COOLIX_24 ->
                Coolix24Protocol.encode(
                    state = state,
                    actionType = actionType,
                    carrierHz = carrierHz,
                )
        }
    }
}
