# Seats and steering-wheel heat: how every brand and API reports and sets them

Research notes on the seat heat/cool and heated-steering-wheel surfaces Bloo talks to:
what each API reports in its status, what each command sends, how the level numbers
encode, and where capability information does and does not exist.

## The shared code table

Almost every Hyundai/Kia/Genesis surface -- status and command alike -- speaks one code
table for a seat, `SEAT_STATUS` in the reference library
(`hyundai_kia_connect_api/const.py`):

| code | meaning |
| --- | --- |
| 0 | Off |
| 1 | On (a seat with a single level; no heat/cool direction known) |
| 2 | Off |
| 3 | Low cool |
| 4 | Medium cool |
| 5 | High cool |
| 6 | Low heat |
| 7 | Medium heat |
| 8 | High heat |

So "off" is written two ways (0 and 2), a level is 3-5 cooling and 6-8 heating, and
1 is "on, level unknown". Bloo's own model, `SeatLevel` (`shared/.../data/Models.kt`),
mirrors 3-8 and treats everything else as `OFF`.

The steering wheel and rear window share a *bundle* code, `HEAT_STATUS`:

| code | meaning |
| --- | --- |
| 0 | Off |
| 1 | Steering wheel and rear window |
| 2 | Rear window only |
| 3 | Steering wheel only |
| 4 | Steering wheel and rear window (EU spelling of 1) |

That is the `heating1` field on the US/Canada commands and the `heatingAccessory`
numbers on Kia's.

## Brand and region matrix

### Hyundai USA and Genesis USA -- BlueLinkApi

Shared by both brands (`repositoryFor`: everything that is not Kia US, Canada or
Europe).

- **Status pull** -- `GET /ac/v2/rcs/rvs/vehicleStatus`, decoded into `VehicleStatus`
  (`BlueLinkApi.status`). Seats arrive flat under `vehicleStatus`:
  `seatHeaterVentState.{fl,fr,rl,rr}SeatHeatState` (0-8), plus `steerWheelHeat`,
  `sideBackWindowHeat`, `sideMirrorHeat`.
- **Command push** -- ICE: `POST /ac/v2/rcs/rsc/start`; EV: `POST /ac/v2/evc/fatc/start`
  (`BlueLinkApiCommands.startClimate`).
  - `heating1` carries the wheel bundle (Bloo sends 3 for wheel on, else 0).
  - `seatHeaterVentInfo { drvSeatHeatState, astSeatHeatState, rlSeatHeatState,
    rrSeatHeatState }` carries the 0-8 seat codes.
  - EV bodies are minimal: seats and duration are sent only on generation 3; ICE
    bodies always carry both plus `username`/`vin` (matches the reference's
    `HyundaiBlueLinkApiUSA.start_climate`).
- **Capability** -- Hyundai's `vehicleDetails` carries `seatConfigurations.seatConfigs`
  (per seat: `heatingCapable`, `ventCapable`, `supportedLevels`, `seatLocationID`),
  plus `steeringWheelHeatCapable` and `sideMirrorHeatCapable`. A captured 2025 Ioniq 5
  had `supportedLevels "2,6,7,8,3,4,5"` for the front seats and `"2,6,8"` for the rear
  (kia_uvo #1085). Bloo reads these now: `seatCapabilityOf` turns them into the seat
  controls the person has not set themselves (`seatConfigFrom`).

### Kia USA -- KiaUsaApi

- **Status pull** -- `POST cmm/gvi` (`KiaUsaApi.fetchInfo`). Seats arrive *nested* in
  the climate block: `vehicleStatus.climate.heatVentSeat.{driverSeat, passengerSeat,
  rearLeftSeat, rearRightSeat}`, each `{ heatVentType, heatVentLevel, heatVentStep }`;
  the wheel is `climate.heatingAccessory.steeringWheel`. Hyundai's flat
  `seatHeaterVentState` is read as a fallback shape.
- **Command push** -- `POST rems/start`, `remoteClimate.heatVentSeat` in the same
  nested shape, `heatingAccessory.steeringWheel` + `steeringWheelStep` for the wheel
  (`KiaUsaApiOperations.climateStartBody`).
- **The two encodings** (`seatSettings` ↔ `seatLevelFromApi`):

  | code | type | level | step |
  | --- | --- | --- | --- |
  | 8 high heat | 1 | 4 | 1 |
  | 7 medium heat | 1 | 3 | 2 |
  | 6 low heat | 1 | 2 | 3 |
  | 5 high cool | 2 | 4 | 1 |
  | 4 medium cool | 2 | 3 | 2 |
  | 3 low cool | 2 | 2 | 3 |
  | off | 0 | 1 | 0 |

  The mapping was determined empirically from Kia's own web interface (kia_uvo #718)
  and confirmed working on a US EV9. Exactly one *status* sample has been observed
  upstream: `{ heatVentType: 0, heatVentLevel: 1 }` on idle seats.
- **Capability** -- not in the normal status. `vehicleConfigReq.seatHeatCoolOption`
  in the gvi request asks for seat configuration (`"1"`); according to
  `kiaaccess-mcp`'s API notes the `climate`/`heatVentSeat` fields only appear when
  `airTempRange: "1"` and `seatHeatCoolOption: "1"` are sent. Kia also validates
  seat-climate capability per car (BetterBlueKit's comment), so an unsupported car
  may reject the command or silently ignore the seats.
- **Field evidence (EV6 GT-Line, owner's reports)** -- four climate starts were sent
  with seat levels (all four seats medium heat, then rear seats off, then rear-left
  low heat). Every reply was `statusCode 0 "Success with response body"`, the wheel
  heat applied (status shows `steeringWheel=1` afterwards), and no seat state ever
  came back. The car accepts the body and ignores the seats, or does not support
  remote seats at all.

### Canada -- CanadaApi (Hyundai, Kia, Genesis)

- **Status pull** -- `seatHeaterVentState` flat (0-8) and `steerWheelHeat`
  (`CanadaApiOperations.parseStatus`). Newer responses also carry a
  `seatHeaterVentInfo` block keyed driver/assist (kia_uvo reads both).
- **Command push** -- `seatHeaterVentCMD { drvSeatOptCmd, astSeatOptCmd,
  rlSeatOptCmd, rrSeatOptCmd }` with the 0-8 codes, plus `heating1` for the wheel.
  Also `wheelHeating` on the legacy EU-style bodies.
- Bloo previously re-scaled the level to a 0-3 heat-only guess here; that was wrong
  (medium heat went out as "off", high heat as "low cool", cooling as "off") and is
  fixed to send the car's own code.

### Europe -- EuApi (CCS2 / GSPA, Hyundai, Kia, Genesis)

- **Status pull, CCS2** -- `status.seatHeaterVentState.{fl,fr,rl,rr}SeatHeatState` and
  `status.steerWheelHeat` (reference `ApiImplType1._update_vehicle_properties`).
  That `status.*` tree belongs to the reference's *non-CCS2* API function; the CCS2
  reply is the `Vehicle` tree below, which is the one Bloo parses. So these paths are
  deliberately unread here: they would be dead code for a CCS2 car.
- **Status pull, GSPA (newer, ccNC)** -- a different tree:
  `Cabin.Seat.Row1.Driver.Climate.State`, `Row1.Passenger`, `Row2.Left`,
  `Row2.Right`, and `Cabin.SteeringWheel.Heat.State` with
  `Cabin.SteeringWheel.Heat.RemoteControl.Step`. Bloo now reads the seats and the
  wheel state from this tree (`gspaSeatState`) into the same `SeatHeaterVentState`
  the other brands use; the legacy CCS2 `status.*` paths are still unread.
- **Command push, CCS2** -- `POST vehicles/{id}/ccs2/control/temperature` with
  `command: start`, `strgWhlHeating` (0/1), `seatClimateInfo { drvSeatClimateState,
  psgSeatClimateState, rlSeatClimateState, rrSeatClimateState }` (0-8), and
  `drvSeatLoc` (`L`/`R`) -- the front pair swaps on right-hand-drive cars, the rear
  pair is named by side and never swaps (`EuApiOperations.startClimate`).
  For GSPA itself there is no separate verified command path: the reference's
  `GspaApiEU.py` keeps remote control gated off (`GSPA_REMOTE_CONTROL_VERIFIED =
  False`, "ships per brand only after live verification"), so the CCS2 command is
  what every client uses.
- **Command push, legacy** -- `{ action: start, options: { heating1, wheelHeating,
  seatHeaterVentCMD } }` on the same endpoint (kia_uvo #1570).

## Capability: where it exists and where it doesn't

| source | capability data |
| --- | --- |
| Hyundai USA `vehicleDetails` | per-seat `heatingCapable`/`ventCapable`/`supportedLevels`; `steeringWheelHeatCapable`; `sideMirrorHeatCapable` |
| Kia USA `cmm/gvi` | only when `seatHeatCoolOption: "1"` (probe); normal status carries none |
| Canada / Europe | none observed |
| Bloo itself | user-set `SeatConfig` per car (which seats heat/cool, wheel), and `BrandCapabilities.seatControlsOnGen5WEv` deciding whether Kia Gen 5W EVs show seat controls |

## How Bloo uses them today

- `SeatLevel` (0-8 model) and `WheelHeatLevel` (0-2) in `shared/.../Models.kt`.
- `SeatScale` (`app/.../ui/SeatSliders.kt`): the front row steps three heat and
  three cool levels, a rear heated seat is a single on. `heatSteps`/`coolSteps` grow
  the scale when the car reports a higher level than assumed.
- `ClimateControlsSection` builds one slider per seat the user configured, and the
  running-climate summary and diagnostics pebble read `status.seatHeaterVentState`.
- Smart climate (`SmartComfort`, `ComfortCaps`) picks seat/wheel levels from the
  weather when the user has configured what the car has.

## Open questions (need a car to answer)

1. Does Kia include `climate.heatVentSeat` in the status with the normal request
   flags, or only with `airTempRange: "1"` and `seatHeatCoolOption: "1"`? The seat
   probe answers this on the next owner report.
2. What are a Kia's per-seat capabilities? `seatConfigurations`-style data would come
   from the probe's gvi reply.
3. Is `steeringWheelStep` inverted (Bloo sends 1 for high, 2 for low)? The wheel
   applies either way on the EV6; the level has never been compared. The sources
   disagree: the reference (`KiaUvoApiUSA.start_climate`) passes the chosen level
   straight through -- its service offers Low as 1 and High as 2 -- while Bloo
   maps high to 1 by analogy with the seat encoding, where step 1 is the highest.
   Kia's own web capture sent `"undefined"` with the wheel off, which settles
   nothing. One comparison on a car answers it.
4. Does a car that ignores seats report them at all? The EV6 reports none to date,
   which is why the parser fix (reading `climate.heatVentSeat`) matters: the next
   report will show what the car actually says after a command.

## Sources

- `hyundai_kia_connect_api` (`KiaUvoApiUSA.py`, `HyundaiBlueLinkApiUSA.py`,
  `KiaUvoApiCA.py`, `ApiImplType1.py`, `const.py`)
- kia_uvo #718 (Kia's own seat payloads, confirmed on an EV9), #986, #1085
  (`seatConfigurations`), #2147
- `kiaaccess-mcp` `docs/KIA-API.md` (climate/heatVentSeat location and flags)
- `Hacksore/bluelinky` (`seatheatvent.ts`, `american.vehicle.ts`,
  `canadian.vehicle.ts`)
- `schmidtwmark/BetterBlueKit` (Kia USA / Hyundai Canada commands)
- `dangerz/nCTRL` (`SeatCodes`, Hyundai US / Canada clients)
- `andyfase/egmp-bluelink-scriptable` (`usa-kia.ts`)
- `huttotw/homebridge-kia-connect` (`types.ts`)
