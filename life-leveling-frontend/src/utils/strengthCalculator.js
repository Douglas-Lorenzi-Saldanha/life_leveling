export function calculateStrength(biceps, bench, squat, deadlift) {

    const values = [
        Number(biceps) || 0,
        Number(bench) || 0,
        Number(squat) || 0,
        Number(deadlift) || 0
    ]

    const averageWeight =
        values.reduce((a, b) => a + b, 0) / values.length

    const maxWeight = 200

    let strength = (averageWeight / maxWeight) * 20

    if (strength > 20) strength = 20
    if (strength < 0) strength = 0

    return strength.toFixed(1)
}