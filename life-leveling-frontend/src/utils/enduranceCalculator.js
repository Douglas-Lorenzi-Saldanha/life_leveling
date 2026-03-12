export function calculateEndurance(minutesRunning) {

    const minutes = Number(minutesRunning) || 0

    const maxMinutes = 180

    let endurance = (minutes / maxMinutes) * 20

    if (endurance > 20) endurance = 20
    if (endurance < 0) endurance = 0

    return endurance.toFixed(1)
}